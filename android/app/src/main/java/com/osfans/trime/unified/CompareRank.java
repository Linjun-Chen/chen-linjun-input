// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.*;
import java.util.regex.*;
import java.text.Normalizer;

/** No editor or audio access. May invite the user to read two independent transcripts.
 * This interface deliberately does not provide a replacement string. */
public final class CompareRank {
    private static final double[] MODEL={-3.122729489237284,-1.76184906471798,3.143067567840029,1.9373395328690104,3.0062189305303066,4.974306277023669,-3.037657232918145,5.96031167505844,-0.358338728481744,-1.3582588162323497,-6.332047946639511,-4.441360106030968,4.992385520585091,-0.005275398461967638};
    public static boolean invite(String raw,String other) { return invite(features(raw,other),MODEL); }
    private static final Pattern TOKEN=Pattern.compile("\\p{IsHan}|[a-z]+(?:['’][a-z]+)*|\\p{N}+");
    private static List<String> tokens(String text) {
        var words=new ArrayList<String>();
        if(text==null || text.length()>4096) return words;
        var m=TOKEN.matcher(Normalizer.normalize(text,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT));
        while(m.find()) {
            if(words.size()>=512) return Collections.emptyList();
            words.add(m.group());
        }
        return words;
    }
    private static double[] describe(List<String> t) {
        int han=0,en=0,switches=0,dups=0,prev=0;
        Set<String> pairs=new HashSet<>();
        for(int i=0;i<t.size();i++) {
            String w=t.get(i);
            int c=w.codePointAt(0);
            int group=c>=0x3400?1:(c>='a' && c<='z'?2:0);
            if(group==1) han++;
            if(group==2) en++;
            if(group!=0 && prev!=0 && group!=prev) switches++;
            if(group!=0) prev=group;
            if(i>0 && !pairs.add(t.get(i-1)+"\t"+w)) dups++;
        }
        return new double[]{han,en,switches,dups,new HashSet<>(t).size()};
    }
    private static int common(List<String> a,List<String> b) {
        int[] last=new int[b.size()+1],now=new int[b.size()+1];
        for(String token:a) {
            for(int j=0;j<b.size();j++) now[j+1]=token.equals(b.get(j))?last[j]+1:Math.max(last[j+1],now[j]);
            int[] temp=last;last=now;now=temp;
        }
        return last[b.size()];
    }
    public static double[] features(String raw,String alt) {
        var a=tokens(raw);var b=tokens(alt);
        double m=a.size(),n=b.size();
        if(m<8 || n<16) return new double[0];
        var u=describe(a);var v=describe(b);
        double shared=common(a,b);
        return new double[]{m/200,n/200,(n-m)/100,1-m/n,shared/m,shared/n,
            (v[0]-u[0])/100,(v[1]-u[1])/100,u[3]/m,v[3]/n,u[4]/m,v[4]/n,
            Math.min(1,v[2]/10),v[0],v[1],v[2]};
    }
    public static boolean invite(double[] f,double[] model) {
        if(f.length!=16 || model.length!=14 || f[2]<0.12 || f[3]<0.15 || f[4]<0.40 ||
                f[13]<6 || f[14]<6 || f[15]<2) return false;
        double score=model[0];
        for(int i=0;i<13;i++) score+=model[i+1]*f[i];
        return 1.0/(1.0+Math.exp(-score))>=0.90;
    }
}
