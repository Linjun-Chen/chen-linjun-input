// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.*;
import java.text.Normalizer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Opt-in insertion review and a separately confirmed draft comparison. No clipboard, history, file or editor access.
 * Compute in the ASR worker and call preview/select from one UI thread.
 */
public final class AdditiveReview implements AutoCloseable {
    private static final Pattern UNIT = Pattern.compile("\\p{IsHan}|[a-zA-Z]+(?:['’][a-zA-Z]+)*|[0-9]+");
    private static final Pattern CLEAN = Pattern.compile("[\\p{IsHan}A-Za-z'’ ,.!?，。！？、…；;：:\\-]+");
    private static final Pattern POLARITY = Pattern.compile(
            "(?i)(?<![a-z])(?:yes|no|not|never|cannot|none|nothing|neither|[a-z]+n['’]t)(?![a-z])|[不没否勿别]");
    private static final Set<String> FILLERS = Set.of(
            "ah","oh","eh","uh","um","hm","hmm","ya","yeah","yea","okay","ok","mm","mhm",
            "嗯","哎","呃","唔","啊","哦","呀","诶","噢","哈","欸","嘛","吧","呢");
    private static final int MIN_ADDITION = 2;
    private static final int MAX_UNITS = 512;
    private static final class Token {
        final int start,end;
        final String key;
        Token(Matcher m) {
            start=m.start(); end=m.end();
            key=m.group().toLowerCase(Locale.ROOT).replace('’','\'');
        }
        boolean han() { return key.codePointAt(0)>127; }
    }
    /** Offset in the untouched original draft, in UTF-16 units. */
    public static final class Patch {
        public final int offset;
        public final String insertion;
        private Patch(int index,String value) { offset=index; insertion=value; }
    }
    private String original,comparison,reference;
    /** QA comparison. A nonempty draft can only open a read-only transcript. */
    public static AdditiveReview practice(String raw,int frames,int rate,BooleanSupplier live,String other) {
        if (raw==null || other==null || rate<=0 || frames<=40L*rate || frames>60L*rate || !live.getAsBoolean()) return null;
        if (raw.isEmpty()) return request(raw,"auto",frames,rate,true,false,false,live,()->other);
        if (!CompareRank.invite(raw,other) || !live.getAsBoolean()) return null;
        AdditiveReview review=new AdditiveReview(raw,new ArrayList<>(),live);
        review.reference=other;
        return review;
    }
    public String reference() { return active()?reference:null; }
    private final ArrayList<Patch> patches;
    private final BitSet selected = new BitSet();
    private BooleanSupplier session;

    private AdditiveReview(String text,ArrayList<Patch> entries,BooleanSupplier live) {
        original=text; patches=entries; session=live;
    }

    public static AdditiveReview request(String original,String language,int frames,int rate,boolean explicit,
                                         boolean secret,boolean edited,BooleanSupplier live,Supplier<String> decode) {
        if (!explicit || edited || secret || rate<=0 || frames<=40L*rate || frames>60L*rate
                || !"auto".equals(language) || original==null || original.length()>4096 || !live.getAsBoolean()) return null;
        List<Token> a=tokens(original);
        if (!original.isEmpty() && a.size()<4) return null;
        String alternate=decode.get();
        if (alternate==null || alternate.length()>4096 || !live.getAsBoolean()) return null;
        List<Token> b=tokens(alternate);
        if (b.size()<12 || b.size()-a.size()<5) return null;
        ArrayList<Patch> proposals=new ArrayList<>();
        if (original.isEmpty()) {
            Set<String> vocabulary=new HashSet<>();
            for (Token t:b) vocabulary.add(t.key);
            if (vocabulary.size()<6 || vocabulary.size()*5<b.size() || !CLEAN.matcher(alternate).matches()) return null;
            proposals.add(new Patch(0,alternate));
        } else {
            int chinese=0,english=0;
            for (Token t:b) {
                if (t.han()) chinese++;
                else if (!Character.isDigit(t.key.charAt(0))) english++;
            }
            if (chinese<6 || english<6) return null;
            int[] match=align(a,b);
            int coverage=0;
            for (int j:match) if (j>=0) coverage++;
            if (coverage*10<a.size()*4) return null;
            boolean established=coverage*10>=a.size()*7 && b.size()-a.size()>=Math.max(10,(a.size()+9)/10);
            SpanGate model=new SpanGate(original,alternate);
            for (int i=1;i<a.size();i++) {
                int left=match[i-1],right=match[i];
                if (left<0 || right-left-1<MIN_ADDITION || right-left>65) continue;
                // Unbroken context on at least one side and a unique original seam.
                if (!(i>=2 && left>0 && match[i-2]==left-1)
                        && !(i+1<a.size() && match[i+1]==right+1)) continue;
                Token l=a.get(i-1),r=a.get(i);
                if (l.key.equals(r.key) || occurrences(a,l.key,r.key)!=1) continue;
                String seam=original.substring(l.end,r.start);
                if (!seam.isEmpty() && !seam.equals(" ")) continue;
                // Validate the full gap before trimming punctuation. The token matcher skips
                // full-width amounts, currencies and other unsupported symbols at the edges.
                String gap=alternate.substring(b.get(left).end,b.get(right).start);
                if (!CLEAN.matcher(gap).matches()) continue;
                String inserted=alternate.substring(b.get(left+1).start,b.get(right-1).end);
                if (!CLEAN.matcher(inserted).matches() || POLARITY.matcher(inserted).find()) continue;
                Set<String> keys=new HashSet<>();
                boolean repetition=false;
                for (int j=left+1;j<right;j++) {
                    String token=b.get(j).key;
                    keys.add(token);
                    if (j>left+2 && token.equals(b.get(j-1).key) && token.equals(b.get(j-2).key)) repetition=true;
                }
                if (repetition || FILLERS.containsAll(keys)) continue;
                if (keys.size()<2 || keys.size()*4<right-left-1) continue;
                if (b.get(left+1).key.equals(l.key) || b.get(right-1).key.equals(r.key)) continue;
                if (!l.han() || !b.get(left+1).han()) inserted=" "+inserted;
                if (seam.isEmpty() && (!r.han() || !b.get(right-1).han())) inserted+=" ";
                Patch item=new Patch(l.end,inserted);
                if (right-left-1<4 && FILLERS.contains(b.get(right-1).key)) continue;
                // A repeated anchor can move the cut outside a negation, date or amount.
                // In sensitive context, verify the alignment on both sides of the gap.
                if (i>=2 && match[i-2]>=0 && left!=match[i-2]+1 &&
                        MeaningGuard.hasRisk(alternate.substring(b.get(match[i-2]).end,b.get(left).start))) continue;
                if (i+1<a.size() && match[i+1]>=0 && right+1!=match[i+1] &&
                        MeaningGuard.hasRisk(alternate.substring(b.get(right).end,b.get(match[i+1]).start))) continue;
                if (MeaningGuard.nearRisk(original,l.end) &&
                        (!(i>=2 && left>0 && match[i-2]==left-1)
                            || !(i+1<a.size() && match[i+1]==right+1))) continue;
                if ((established && right-left-1>=4 || model.keep(original,item))
                        && !MeaningGuard.blocked(original,item)) proposals.add(item);
            }
        }
        if (proposals.isEmpty() || !live.getAsBoolean()) return null;
        return new AdditiveReview(original,proposals,live);
    }
    private static List<Token> tokens(String text) {
        ArrayList<Token> tokens=new ArrayList<>();
        Matcher m=UNIT.matcher(text);
        while(m.find()) {
            if (tokens.size()==MAX_UNITS) return Collections.emptyList();
            tokens.add(new Token(m));
        }
        return tokens;
    }
    private static int occurrences(List<Token> text,String left,String right) {
        int count=0;
        for (int i=1;i<text.size();i++) if (text.get(i-1).key.equals(left) && text.get(i).key.equals(right)) count++;
        return count;
    }

    /** Longest ordered match, rewarding adjacent words. Bounded table, no recursion. */
    private static int[] align(List<Token> a,List<Token> b) {
        int n=a.size(),m=b.size();
        int[] prev=new int[m+1],row=new int[m+1];
        byte[][] trace=new byte[n+1][m+1];
        for (int i=1;i<=n;i++) {
            for (int j=1;j<=m;j++) {
                boolean up=prev[j]>=row[j-1];
                row[j]=up?prev[j]:row[j-1];
                trace[i][j]=(byte)(up?1:2);
                if (!a.get(i-1).key.equals(b.get(j-1).key)) continue;
                int score=prev[j-1]+4+(trace[i-1][j-1]==3?3:0);
                if (score>row[j]) { row[j]=score; trace[i][j]=3; }
            }
            int[] tmp=prev; prev=row; row=tmp;
        }
        int[] out=new int[n];
        Arrays.fill(out,-1);
        while(n>0 && m>0) {
            byte step=trace[n][m];
            if (step==1) n--;
            else if (step==2) m--;
            else out[--n]=--m;
        }
        return out;
    }

    public List<Patch> proposals() {
        return active()?Collections.unmodifiableList(patches):Collections.emptyList();
    }
    public String preview() {
        if (!active()) return null;
        StringBuilder result=new StringBuilder(original);
        for (int i=patches.size()-1;i>=0;i--) if (selected.get(i)) {
            Patch p=patches.get(i);
            result.insert(p.offset,p.insertion);
        }
        return result.toString();
    }
    public boolean select(int index,boolean accept,String current,boolean edited,boolean secret) {
        if (edited || secret || current==null || !current.equals(preview())) { close(); return false; }
        if (index<0 || index>=patches.size()) return false;
        comparison=null;
        selected.set(index,accept);
        return true;
    }
    private boolean active() {
        if (session!=null && !session.getAsBoolean()) close();
        return session!=null;
    }
    @Override public void close() {
        reference=null; comparison=null; selected.clear(); patches.clear(); original=null; session=null;
    }

    /** Same decoder output as the insertion review. Whole drafts are never preselected. */
    public static AdditiveReview inspect(String raw,String language,int frames,int rate,boolean explicit,
                                         boolean secret,boolean edited,BooleanSupplier live,String other) {
        if (!explicit || secret || edited || !"auto".equals(language) || rate<=0
                || frames<=40L*rate || frames>60L*rate || raw==null || other==null
                || raw.length()>4096 || other.length()>4096 || !live.getAsBoolean()) return null;
        AdditiveReview result=request(raw,language,frames,rate,true,false,false,live,()->other);
        if (canCompare(raw,other) && live.getAsBoolean()) {
            if (result==null) result=new AdditiveReview(raw,new ArrayList<>(),live);
            result.comparison=other;
        }
        return result!=null && result.active()?result:null;
    }
    private static boolean canCompare(String raw,String other) {
        List<Token> a=tokens(raw),b=tokens(other);
        if (a.size()<8 || b.size()<a.size()+24 || b.size()*2<a.size()*3
                || !CLEAN.matcher(raw).matches() || !CLEAN.matcher(other).matches()) return false;
        int han=0,switches=0;
        Set<String> distinct=new HashSet<>();
        for (int i=0;i<b.size();i++) {
            Token t=b.get(i);
            if (t.han()) han++;
            if (i>0 && t.han()!=b.get(i-1).han()) switches++;
            if (i>=2 && t.key.equals(b.get(i-1).key) && t.key.equals(b.get(i-2).key)) return false;
            distinct.add(t.key);
        }
        if (han<6 || b.size()-han<6 || switches<2 || distinct.size()*4<b.size()) return false;
        int cover=0;
        for (int j:align(a,b)) if (j>=0) cover++;
        return cover*2>=a.size() && MeaningGuard.signature(raw).equals(MeaningGuard.signature(other));
    }
    public String comparison() { return active()?comparison:null; }
    /** Consumes this preview once. Never sends text to the target editor. */
    public String takeComparison(String current,boolean edited,boolean secret) {
        String value=(!edited && !secret && active() && original.equals(current))?comparison:null;
        close();
        return value;
    }

    /** Additional conservative guard for the confirmation-only practice reranker.
     * These expressions are deliberately not used for rewriting or term suggestions. */
    private static final Pattern ACTION_TIME_MONEY = Pattern.compile(
        "延期|延迟|延遲|暂缓|暫緩|删除|刪除|清空|清除|移除|归还|歸還|改期|改签|改簽|退订|退訂|"
        +"退出|驳回|駁回|略过|略過|跳过|跳過|停止|撤单|撤單|废止|廢止|暂停|暫停|禁用|停发|中止|终止|終止|"
        +"屏蔽|阻止|取消|解約|解约|作废|退回|退货|退貨|退票|退款|扣款|转账|轉賬|转帐|汇款|匯款|扣费|扣費|付款|支付|"
        +"折半|减半|減半|半价|半價|首付|尾款|全款|欧元|歐元|港币|港幣|港元|日元|日圆|日圓|英镑|英鎊|新币|新幣|美金|韩元|韓元|澳元|加元|"
        +"[上下本每当當这這][个個]?月|隔天|隔日|稍后|稍後|每周|每週|清晨|傍晚|深夜|[明今去每]年|本季度|下季度|下周|下週|今晚|后日|"
        +"(?i)(?<![a-z])(?:"
        +"(?:void|discard|block|unblock|skip|hold|delay|prevent|abort|reject|postpon|remov|declin|revok|refus|disabl|delet|withdraw|abandon|reschedul|cancel|stopp|paus|return|refund|defer|retract|suspend|terminat|forbid|revers|expir|rescind)"
        +"(?:e|es|s|ed|d|ing|ped|ping|n|led|ling|red|ring)?|withdrew|held|undo|undid|undone|undoing|"
        +"usd|eur|gbp|hkd|cny|rmb|jpy|sgd|aud|cad|yen|rupees?|francs?|cents?|half|quarter|dozen|grand|thousands?|"
        +"january|february|march|april|may(?=\\s+\\d)|june|july|august|september|october|november|december|"
        +"fortnight|(?:this|next|last|every|each)[ -]+(?:day|week|month|year|quarter|morning|evening|night)|"
        +"(?:after|before)[ -]+(?:breakfast|lunch|dinner|noon|midnight)|weekly|monthly|annually"
        +")(?![a-z])");
    private static List<String> protectedActions(String source) {
        String s = Normalizer.normalize(source, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        s = s.replaceAll("(?<=\\p{IsHan})[\\s·-]+(?=\\p{IsHan})", "");
        var match = ACTION_TIME_MONEY.matcher(s);
        var actions = new ArrayList<String>();
        while (match.find()) {
            actions.add(s.substring(Math.max(0,match.start()-3),Math.min(s.length(),match.end()+3)));
        }
        return actions;
    }
    static boolean sensitiveDifference(String first, String second) {
        if (first == null || second == null || first.length() > 4096 || second.length() > 4096) return true;
        return !MeaningGuard.signature(first).equals(MeaningGuard.signature(second))
            || !protectedActions(first).equals(protectedActions(second));
    }
    private static final class MeaningGuard {
        private static final Pattern RISK = Pattern.compile(
            "\\p{N}|[%％¥￥$€£]|[零〇一二三四五六七八九十百千万亿兩两萬億兆壹贰叁肆伍陆柒捌玖拾佰仟廿貳參陸]"
            +"|否认|否認|否决|否決|禁止|作廢|不许|不准|不要|不得|不能|不可|不会|不會|没有|沒有|必须|必須|[不没無无勿别未否禁莫甭非沒別]|取消|撤销|拒绝|除外|放弃|撤回|作废|停用|延后|推迟|撤銷|拒絕|放棄"
            +"|[昨今明]天|明早|今晚|明晚|后日|明日|後天|下月|上月|下个星期|翌日|礼拜|禮拜|下星期|周[日天]|[早晚]上|[上下本这]周|星期|前天|后天|凌晨|上午|下午|周末|月底|年初|元整|人民币|美元"
            +"|(?i)(?<![a-z])(?:zero|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|"
            +"[a-z]+teen|twenty|thirty|forty|fifty|sixty|seventy|eighty|ninety|hundred|thousand|million|billion|"
            +"dollars?|yuan|euros?|percent|pounds?|tomorrow|today|yesterday|midnight|noon|"
            +"monday|tuesday|wednesday|thursday|friday|saturday|sunday|pm|tonight|weekend|next[ -]+(?:week|month)|"
            +"yes|no|not|neither|never|nothing|none|without|cannot|unless|except|decline|refuse|cancel(?:led|ed)?|deny|stop|abort|reject|exclude|first|second|third|[a-z]+n['’]t)(?![a-z])");
        // Only remove the numeral sense when the immediate context is unambiguous.
        private static final Pattern IDIOM=Pattern.compile(
            "(?<![第周零〇一二三四五六七八九十百千万两壹\\p{N}])一(?=起|下|直|样|樣|般|边|邊|致|些|向|同|切|定|共|律|并|併|贯|齐|路|方面)");
        private static final Pattern CJK_GAP=Pattern.compile("(?<=\\p{IsHan})[\\s·-]+(?=\\p{IsHan})");
        private static String normalize(String source) {
            String s=Normalizer.normalize(source,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
            s=CJK_GAP.matcher(s).replaceAll("");
            return IDIOM.matcher(s).replaceAll("_");
        }
        // Require identical ordered risk markers and their immediate context in both drafts.
        static List<String> signature(String source) {
            String s=normalize(source);
            var found=RISK.matcher(s);
            var result=new ArrayList<String>();
            while (found.find()) {
                result.add(s.substring(Math.max(0,found.start()-3),Math.min(s.length(),found.end()+3)));
            }
            return result;
        }
        static boolean hasRisk(String text) { return RISK.matcher(normalize(text)).find(); }
        static boolean nearRisk(String raw,int index) {
            return RISK.matcher(normalize(raw.substring(Math.max(0,index-5),Math.min(raw.length(),index+5)))).find();
        }
        static boolean blocked(String raw,Patch patch) {
            if (RISK.matcher(normalize(patch.insertion)).find()) return true;
            String left=raw.substring(0,patch.offset),right=raw.substring(patch.offset);
            // Catch a date or negation assembled across a join, and splits within a protected phrase.
            String prefix=normalize(left.trim());
            var edge=RISK.matcher(prefix);
            while (edge.find()) if (edge.end()==prefix.length()) return true;
            if (RISK.matcher(normalize(right.trim())).lookingAt()) return true;
            String after=left+patch.insertion+right;
            return !markers(raw).equals(markers(after));
        }
        private static List<String> markers(String text) {
            var matcher=RISK.matcher(normalize(text));
            var out=new ArrayList<String>();
            while(matcher.find()) out.add(matcher.group());
            return out;
        }
    }

    private static final class SpanGate {
        private static final Set<String> FILL = Set.of("oh ah eh uh um hmm er ya yeah okay ok like you know so just that then the 啊 哈 嗯 呃 吧 这 个 的 他 那 然 后 就 是".split(" "));
        private static final Pattern TOKEN = Pattern.compile("\\p{IsHan}|[a-z0-9]+(?:['’][a-z0-9]+)*|[\\p{L}\\p{N}]");
        private static final Pattern PUNCT = Pattern.compile("[，。！？,.!?]");
        private static List<String> tokens(String text) {
            var m=TOKEN.matcher(Normalizer.normalize(text,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT));
            var list=new ArrayList<String>();
            while (m.find()) list.add(m.group().replace('’','\''));
            return list;
        }
        private static boolean wide(String s) {return s.codePointAt(0)>=0x3400;}
        private static double one(boolean flag) {return flag ? 1.0 : 0.0;}
        private final List<String> words;
        private final Set<String> vocabulary;
        private final double fraction,extra;
        public SpanGate(String raw,String other) {
            words=tokens(raw);
            vocabulary=new HashSet<>(words);
            var alternate=tokens(other);
            var remaining=new HashMap<String,Integer>();
            for (var t:words) remaining.put(t,remaining.getOrDefault(t,0)+1);
            int count=0;
            for (var t:alternate) {
                int n=remaining.getOrDefault(t,0);
                if (n>0) {remaining.put(t,n-1); count++;}
            }
            fraction=count/(double)Math.max(1,words.size());
            extra=1.0-words.size()/(double)Math.max(1,alternate.size());
        }
        public boolean keep(String raw,AdditiveReview.Patch patch) {
            if (raw.isEmpty() || patch.offset<=0 || patch.offset>=raw.length()) return false;
            var left=tokens(raw.substring(0,patch.offset));
            var right=tokens(raw.substring(patch.offset));
            var added=tokens(patch.insertion);
            if (left.isEmpty() || right.isEmpty() || added.isEmpty() || words.isEmpty()) return false;
            var context=new HashSet<>(left.subList(Math.max(0,left.size()-4),left.size()));
            context.addAll(right.subList(0,Math.min(4,right.size())));
            int count=0,novel=0,echo=0,fill=0;
            for (var t:added) {
                if (wide(t)) count++;
                if (!vocabulary.contains(t)) novel++;
                if (context.contains(t)) echo++;
                if (FILL.contains(t)) fill++;
            }
            double n=added.size();
            double[] features={Math.min(n,12)/12,one(n<4),new HashSet<>(added).size()/n,
                one(count>0),one(count>0 && count<n),novel/n,echo/n,fill/n,
                one(PUNCT.matcher(patch.insertion).find()),one(wide(left.get(left.size()-1))!=wide(right.get(0))),
                one(Math.min(left.size(),right.size())<5),fraction,extra,Math.min(1.0,5*n/words.size())};
            if(features.length!=Weights.W.length) throw new IllegalStateException();
            double score=Weights.B;
            for (int i=0;i<features.length;i++) score+=features[i]*Weights.W[i];
            return 1.0/(1.0+Math.exp(-score))>=Weights.LIMIT;
        }
    }

    private static final class Weights {
        static final double[] W={1.42961965110985,-0.7637271311812954,-2.0149495429853665,1.0286225919493424,-0.8440145003282218,-1.0670368608833571,-0.2661758166708472,1.4471739345474202,1.1915707552622987,0.7580314145722722,0.6574766454781372,3.3166021380911355,0.9983427265904978,1.3987303547374903};
        static final double B=-0.3784039224903646;
        static final double LIMIT=0.89;
    }
}
