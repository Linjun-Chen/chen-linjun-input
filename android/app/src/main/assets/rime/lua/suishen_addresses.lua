-- Optional city and street priority for Rime. Place after
-- suishen_discovery. The switch is off unless the user explicitly opts in.
-- Do not predict a location or read surrounding text.
local M = {}
local short = require("suishen_street_keys")
local function active(env)
    local ctx = env.engine.context
    if not ctx:get_option("suishen_addresses") or env.engine.schema.schema_id ~= "rime_ice" then return false end
    if ctx:get_option("ascii_mode") or ctx:get_option("traditionalization")
        or ctx:get_option("_suishen_private") or ctx:get_option("_suishen_disable_lexicon") then return false end
    local raw = ctx.input
    if raw and #raw>32 and (env.limit~=7 or not ctx:get_option("_suishen_street_first")) then return false end
    return raw and ctx.caret_pos == #raw and #raw >= 3 and #raw <= 40 and raw:match("^[a-z]+$") ~= nil
end
function M.tags_match(seg, env)
    return active(env) and seg.start == 0 and seg._end == #env.engine.context.input
end
function M.init(env)
    env.limit = env.engine.schema.config:get_int("menu/page_size") or 7
end
-- Only an explicit initial of the last road character is a shortcut.
-- A regular pinyin word can also return a road completion in a later slot.
local tails = {["路"]="l",["街"]="j",["道"]="d",["桥"]="q",["巷"]="x",
               ["弄"]="nl",["同"]="t",["里"]="l",["段"]="d",["堤"]="d",
               ["场"]="c",["线"]="x",["厦"]="s"}
-- A candidate must begin with a known city label and its exact pinyin.
-- Only the remaining letters can represent one initial per street character.
local cityPrefixes = {
 ["七台河"]="|qitaihe|",
 ["万宁"]="|wanning|",
 ["万源"]="|wanyuan|",
 ["三亚"]="|sanya|",
 ["三明"]="|sanming|",
 ["三沙"]="|sansha|",
 ["三河"]="|sanhe|",
 ["三门峡"]="|sanmenxia|",
 ["上海"]="|shanghai|",
 ["上饶"]="|shangrao|",
 ["东兴"]="|dongxing|",
 ["东台"]="|dongtai|",
 ["东方"]="|dongfang|",
 ["东港"]="|donggang|",
 ["东莞"]="|dongguan|",
 ["东营"]="|dongying|",
 ["东阳"]="|dongyang|",
 ["个旧"]="|gejiu|",
 ["中卫"]="|zhongwei|",
 ["中山"]="|zhongshan|",
 ["丰城"]="|fengcheng|",
 ["丰镇"]="|fengzhen|",
 ["临夏"]="|linxia|",
 ["临江"]="|linjiang|",
 ["临汾"]="|linfen|",
 ["临沂"]="|linyi|",
 ["临沧"]="|lincang|",
 ["临海"]="|linhai|",
 ["临清"]="|linqing|",
 ["临湘"]="|linxiang|",
 ["丹东"]="|dandong|",
 ["丹江口"]="|danjiangkou|",
 ["丹阳"]="|danyang|",
 ["丽水"]="|lishui|",
 ["丽江"]="|lijiang|",
 ["义乌"]="|yiwu|",
 ["乌兰察布"]="|wulanchabu|",
 ["乌兰浩特"]="|wulanhaote|",
 ["乌海"]="|wuhai|",
 ["乌苏"]="|wusu|",
 ["乌鲁木齐"]="|wulumuqi|",
 ["乐山"]="|leshan|",
 ["乐平"]="|leping|",
 ["乐昌"]="|lechang|",
 ["乐清"]="|yueqing|",
 ["乐陵"]="|laoling|",
 ["九江"]="|jiujiang|",
 ["乳山"]="|rushan|",
 ["二连浩特"]="|erlianhaote|",
 ["云浮"]="|yunfu|",
 ["五大连池"]="|wudalianchi|",
 ["五家渠"]="|wujiaqu|",
 ["五常"]="|wuchang|",
 ["五指山"]="|wuzhishan|",
 ["井冈山"]="|jinggangshan|",
 ["京山"]="|jingshan|",
 ["亳州"]="|bozhou|",
 ["什邡"]="|shifang|",
 ["仁怀"]="|renhuai|",
 ["介休"]="|jiexiu|",
 ["仙桃"]="|xiantao|",
 ["仪征"]="|yizheng|",
 ["任丘"]="|renqiu|",
 ["伊宁"]="|yining|",
 ["伊春"]="|yichun|",
 ["会理"]="|huili|",
 ["余姚"]="|yuyao|",
 ["佛山"]="|foshan|",
 ["佳木斯"]="|jiamusi|",
 ["侯马"]="|houma|",
 ["保定"]="|baoding|",
 ["保山"]="|baoshan|",
 ["信宜"]="|xinyi|",
 ["信阳"]="|xinyang|",
 ["儋州"]="|danzhou|",
 ["克拉玛依"]="|kelamayi|",
 ["公主岭"]="|gongzhuling|",
 ["六安"]="|luan|",
 ["六盘水"]="|liupanshui|",
 ["兰州"]="|lanzhou|",
 ["兰溪"]="|lanxi|",
 ["共青城"]="|gongqingcheng|",
 ["兴义"]="|xingyi|",
 ["兴仁"]="|xingren|",
 ["兴化"]="|xinghua|",
 ["兴城"]="|xingcheng|",
 ["兴宁"]="|xingning|",
 ["兴平"]="|xingping|",
 ["内江"]="|neijiang|",
 ["冷水江"]="|lengshuijiang|",
 ["凌海"]="|linghai|",
 ["凌源"]="|lingyuan|",
 ["凤城"]="|fengcheng|",
 ["凭祥"]="|pingxiang|",
 ["凯里"]="|kaili|",
 ["利川"]="|lichuan|",
 ["包头"]="|baotou|",
 ["化州"]="|huazhou|",
 ["北京"]="|beijing|",
 ["北安"]="|beian|",
 ["北屯"]="|beitun|",
 ["北流"]="|beiliu|",
 ["北海"]="|beihai|",
 ["北票"]="|beipiao|",
 ["北镇"]="|beizhen|",
 ["十堰"]="|shiyan|",
 ["华亭"]="|huating|",
 ["华蓥"]="|huaying|",
 ["华阴"]="|huayin|",
 ["南京"]="|nanjing|",
 ["南充"]="|nanchong|",
 ["南宁"]="|nanning|",
 ["南安"]="|nanan|",
 ["南宫"]="|nangong|",
 ["南平"]="|nanping|",
 ["南昌"]="|nanchang|",
 ["南通"]="|nantong|",
 ["南阳"]="|nanyang|",
 ["南雄"]="|nanxiong|",
 ["博乐"]="|bole|",
 ["卫辉"]="|weihui|",
 ["原平"]="|yuanping|",
 ["厦门"]="|xiamen|",
 ["双河"]="|shuanghe|",
 ["双辽"]="|shuangliao|",
 ["双鸭山"]="|shuangyashan|",
 ["古交"]="|gujiao|",
 ["句容"]="|jurong|",
 ["可克达拉"]="|kekedala|",
 ["台山"]="|taishan|",
 ["台州"]="|taizhou|",
 ["合作"]="|hezuo|",
 ["合山"]="|heshan|",
 ["合肥"]="|hefei|",
 ["吉安"]="|jian|",
 ["吉林"]="|jilin|",
 ["吉首"]="|jishou|",
 ["同仁"]="|tongren|",
 ["同江"]="|tongjiang|",
 ["吐鲁番"]="|tulufan|",
 ["吕梁"]="|lvliang|",
 ["启东"]="|qidong|",
 ["吴川"]="|wuchuan|",
 ["吴忠"]="|wuzhong|",
 ["周口"]="|zhoukou|",
 ["呼伦贝尔"]="|hulunbeier|",
 ["呼和浩特"]="|huhehaote|",
 ["和田"]="|hetian|",
 ["和龙"]="|helong|",
 ["咸宁"]="|xianning|",
 ["咸阳"]="|xianyang|",
 ["哈密"]="|hami|",
 ["哈尔滨"]="|haerbin|",
 ["唐山"]="|tangshan|",
 ["商丘"]="|shangqiu|",
 ["商洛"]="|shangluo|",
 ["喀什"]="|kashi|",
 ["嘉兴"]="|jiaxing|",
 ["嘉峪关"]="|jiayuguan|",
 ["四会"]="|sihui|",
 ["四平"]="|siping|",
 ["固原"]="|guyuan|",
 ["图们"]="|tumen|",
 ["图木舒克"]="|tumushuke|",
 ["大冶"]="|daye|",
 ["大同"]="|datong|",
 ["大安"]="|daan|",
 ["大庆"]="|daqing|",
 ["大理"]="|dali|",
 ["大石桥"]="|dashiqiao|",
 ["大连"]="|dalian|",
 ["天水"]="|tianshui|",
 ["天津"]="|tianjin|",
 ["天长"]="|tianzhang|",
 ["天门"]="|tianmen|",
 ["太仓"]="|taicang|",
 ["太原"]="|taiyuan|",
 ["奎屯"]="|kuitun|",
 ["如皋"]="|rugao|",
 ["威海"]="|weihai|",
 ["娄底"]="|loudi|",
 ["嫩江"]="|nenjiang|",
 ["子长"]="|zizhang|",
 ["孝义"]="|xiaoyi|",
 ["孝感"]="|xiaogan|",
 ["孟州"]="|mengzhou|",
 ["宁乡"]="|ningxiang|",
 ["宁国"]="|ningguo|",
 ["宁安"]="|ningan|",
 ["宁德"]="|ningde|",
 ["宁波"]="|ningbo|",
 ["安丘"]="|anqiu|",
 ["安国"]="|anguo|",
 ["安宁"]="|anning|",
 ["安庆"]="|anqing|",
 ["安康"]="|ankang|",
 ["安阳"]="|anyang|",
 ["安陆"]="|anlu|",
 ["安顺"]="|anshun|",
 ["定州"]="|dingzhou|",
 ["定西"]="|dingxi|",
 ["宜兴"]="|yixing|",
 ["宜城"]="|yicheng|",
 ["宜宾"]="|yibin|",
 ["宜昌"]="|yichang|",
 ["宜春"]="|yichun|",
 ["宜都"]="|yidou|",
 ["宝鸡"]="|baoji|",
 ["宣城"]="|xuancheng|",
 ["宣威"]="|xuanwei|",
 ["宿州"]="|suzhou|",
 ["宿迁"]="|suqian|",
 ["密山"]="|mishan|",
 ["富锦"]="|fujin|",
 ["寿光"]="|shouguang|",
 ["射洪"]="|shehong|",
 ["尚志"]="|shangzhi|",
 ["山南"]="|shannan|",
 ["岑溪"]="|cenxi|",
 ["岳阳"]="|yueyang|",
 ["峨眉山"]="|emeishan|",
 ["崇州"]="|chongzhou|",
 ["崇左"]="|chongzuo|",
 ["嵊州"]="|shengzhou|",
 ["巢湖"]="|chaohu|",
 ["巩义"]="|gongyi|",
 ["巴中"]="|bazhong|",
 ["巴彦淖尔"]="|bayannaoer|",
 ["常宁"]="|changning|",
 ["常州"]="|changzhou|",
 ["常德"]="|changde|",
 ["常熟"]="|changshu|",
 ["平凉"]="|pingliang|",
 ["平度"]="|pingdu|",
 ["平果"]="|pingguo|",
 ["平泉"]="|pingquan|",
 ["平湖"]="|pinghu|",
 ["平顶山"]="|pingdingshan|",
 ["广元"]="|guangyuan|",
 ["广安"]="|guangan|",
 ["广州"]="|guangzhou|",
 ["广德"]="|guangde|",
 ["广水"]="|guangshui|",
 ["广汉"]="|guanghan|",
 ["庄河"]="|zhuanghe|",
 ["庆阳"]="|qingyang|",
 ["庐山"]="|lushan|",
 ["库尔勒"]="|kuerlei|",
 ["库车"]="|kuche|",
 ["应城"]="|yingcheng|",
 ["康定"]="|kangding|",
 ["廉江"]="|lianjiang|",
 ["廊坊"]="|langfang|",
 ["延吉"]="|yanji|",
 ["延安"]="|yanan|",
 ["建德"]="|jiande|",
 ["建瓯"]="|jianou|",
 ["开原"]="|kaiyuan|",
 ["开封"]="|kaifeng|",
 ["开平"]="|kaiping|",
 ["开远"]="|kaiyuan|",
 ["张家口"]="|zhangjiakou|",
 ["张家港"]="|zhangjiagang|",
 ["张家界"]="|zhangjiajie|",
 ["张掖"]="|zhangye|",
 ["弥勒"]="|mile|",
 ["当阳"]="|dangyang|",
 ["彬州"]="|binzhou|",
 ["彭州"]="|pengzhou|",
 ["徐州"]="|xuzhou|",
 ["德令哈"]="|delingha|",
 ["德兴"]="|dexing|",
 ["德州"]="|dezhou|",
 ["德惠"]="|dehui|",
 ["德阳"]="|deyang|",
 ["忻州"]="|xinzhou|",
 ["怀仁"]="|huairen|",
 ["怀化"]="|huaihua|",
 ["恩平"]="|enping|",
 ["恩施"]="|enshi|",
 ["惠州"]="|huizhou|",
 ["慈溪"]="|cixi|",
 ["成都"]="|chengdu|",
 ["扎兰屯"]="|zhalantun|",
 ["扬中"]="|yangzhong|",
 ["扬州"]="|yangzhou|",
 ["扶余"]="|fuyu|",
 ["承德"]="|chengde|",
 ["抚州"]="|fuzhou|",
 ["抚远"]="|fuyuan|",
 ["抚顺"]="|fushun|",
 ["拉萨"]="|lasa|",
 ["招远"]="|zhaoyuan|",
 ["揭阳"]="|jieyang|",
 ["攀枝花"]="|panzhihua|",
 ["敦化"]="|dunhua|",
 ["敦煌"]="|dunhuang|",
 ["文山"]="|wenshan|",
 ["文昌"]="|wenchang|",
 ["新乐"]="|xinle|",
 ["新乡"]="|xinxiang|",
 ["新余"]="|xinyu|",
 ["新密"]="|xinmi|",
 ["新星"]="|xinxing|",
 ["新民"]="|xinmin|",
 ["新沂"]="|xinyi|",
 ["新泰"]="|xintai|",
 ["新郑"]="|xinzheng|",
 ["无为"]="|wuwei|",
 ["无锡"]="|wuxi|",
 ["日喀则"]="|rikaze|",
 ["日照"]="|rizhao|",
 ["旬阳"]="|xunyang|",
 ["昆山"]="|kunshan|",
 ["昆明"]="|kunming|",
 ["昆玉"]="|kunyu|",
 ["昌吉"]="|changji|",
 ["昌邑"]="|changyi|",
 ["昌都"]="|changdou|",
 ["明光"]="|mingguang|",
 ["昭通"]="|zhaotong|",
 ["晋中"]="|jinzhong|",
 ["晋城"]="|jincheng|",
 ["晋州"]="|jinzhou|",
 ["普宁"]="|puning|",
 ["普洱"]="|puer|",
 ["景德镇"]="|jingdezhen|",
 ["景洪"]="|jinghong|",
 ["曲阜"]="|qufu|",
 ["曲靖"]="|qujing|",
 ["朔州"]="|shuozhou|",
 ["朝阳"]="|chaoyang|",
 ["本溪"]="|benxi|",
 ["来宾"]="|laibin|",
 ["杭州"]="|hangzhou|",
 ["松原"]="|songyuan|",
 ["松滋"]="|songzi|",
 ["林州"]="|linzhou|",
 ["林芝"]="|linzhi|",
 ["枝江"]="|zhijiang|",
 ["枣庄"]="|zaozhuang|",
 ["枣阳"]="|zaoyang|",
 ["柳州"]="|liuzhou|",
 ["栖霞"]="|qixia|",
 ["株洲"]="|zhuzhou|",
 ["根河"]="|genhe|",
 ["格尔木"]="|geermu|",
 ["桂平"]="|guiping|",
 ["桂林"]="|guilin|",
 ["桐乡"]="|tongxiang|",
 ["桐城"]="|tongcheng|",
 ["桦甸"]="|huadian|",
 ["梅州"]="|meizhou|",
 ["梅河口"]="|meihekou|",
 ["梧州"]="|wuzhou|",
 ["楚雄"]="|chuxiong|",
 ["榆林"]="|yulin|",
 ["榆树"]="|yushu|",
 ["樟树"]="|zhangshu|",
 ["横州"]="|hengzhou|",
 ["武冈"]="|wugang|",
 ["武夷山"]="|wuyishan|",
 ["武威"]="|wuwei|",
 ["武安"]="|wuan|",
 ["武汉"]="|wuhan|",
 ["武穴"]="|wuxue|",
 ["毕节"]="|bijie|",
 ["水富"]="|shuifu|",
 ["永城"]="|yongcheng|",
 ["永安"]="|yongan|",
 ["永州"]="|yongzhou|",
 ["永康"]="|yongkang|",
 ["永济"]="|yongji|",
 ["汉中"]="|hanzhong|",
 ["汉川"]="|hanchuan|",
 ["汕头"]="|shantou|",
 ["汕尾"]="|shanwei|",
 ["汝州"]="|ruzhou|",
 ["江山"]="|jiangshan|",
 ["江油"]="|jiangyou|",
 ["江门"]="|jiangmen|",
 ["江阴"]="|jiangyin|",
 ["池州"]="|chizhou|",
 ["汨罗"]="|miluo|",
 ["汾阳"]="|fenyang|",
 ["沁阳"]="|qinyang|",
 ["沅江"]="|yuanjiang|",
 ["沈阳"]="|shenyang|",
 ["沙河"]="|shahe|",
 ["沙湾"]="|shawan|",
 ["沧州"]="|cangzhou|",
 ["河池"]="|hechi|",
 ["河津"]="|hejin|",
 ["河源"]="|heyuan|",
 ["河间"]="|hejian|",
 ["泉州"]="|quanzhou|",
 ["泊头"]="|botou|",
 ["泰兴"]="|taixing|",
 ["泰安"]="|taian|",
 ["泰州"]="|taizhou|",
 ["泸州"]="|luzhou|",
 ["泸水"]="|lushui|",
 ["洛阳"]="|luoyang|",
 ["津市"]="|jinshi|",
 ["洪江"]="|hongjiang|",
 ["洪湖"]="|honghu|",
 ["洮南"]="|taonan|",
 ["济南"]="|jinan|",
 ["济宁"]="|jining|",
 ["济源"]="|jiyuan|",
 ["浏阳"]="|liuyang|",
 ["海东"]="|haidong|",
 ["海口"]="|haikou|",
 ["海城"]="|haicheng|",
 ["海宁"]="|haining|",
 ["海安"]="|haian|",
 ["海林"]="|hailin|",
 ["海阳"]="|haiyang|",
 ["涟源"]="|lianyuan|",
 ["涿州"]="|zhuozhou|",
 ["淄博"]="|zibo|",
 ["淮北"]="|huaibei|",
 ["淮南"]="|huainan|",
 ["淮安"]="|huaian|",
 ["深圳"]="|shenzhen|",
 ["深州"]="|shenzhou|",
 ["清远"]="|qingyuan|",
 ["清镇"]="|qingzhen|",
 ["温岭"]="|wenling|",
 ["温州"]="|wenzhou|",
 ["渭南"]="|weinan|",
 ["湖州"]="|huzhou|",
 ["湘乡"]="|xiangxiang|",
 ["湘潭"]="|xiangtan|",
 ["湛江"]="|zhanjiang|",
 ["溧阳"]="|liyang|",
 ["滁州"]="|chuzhou|",
 ["滕州"]="|tengzhou|",
 ["满洲里"]="|manzhouli|",
 ["滦州"]="|luanzhou|",
 ["滨州"]="|binzhou|",
 ["漠河"]="|mohe|",
 ["漯河"]="|luohe|",
 ["漳州"]="|zhangzhou|",
 ["潍坊"]="|weifang|",
 ["潜山"]="|qianshan|",
 ["潜江"]="|qianjiang|",
 ["潮州"]="|chaozhou|",
 ["澄江"]="|chengjiang|",
 ["濮阳"]="|puyang|",
 ["灯塔"]="|dengta|",
 ["灵宝"]="|lingbao|",
 ["灵武"]="|lingwu|",
 ["烟台"]="|yantai|",
 ["焦作"]="|jiaozuo|",
 ["牙克石"]="|yakeshi|",
 ["牡丹江"]="|mudanjiang|",
 ["玉林"]="|yulin|",
 ["玉树"]="|yushu|",
 ["玉溪"]="|yuxi|",
 ["玉环"]="|yuhuan|",
 ["玉门"]="|yumen|",
 ["珠海"]="|zhuhai|",
 ["珲春"]="|hunchun|",
 ["琼海"]="|qionghai|",
 ["瑞丽"]="|ruili|",
 ["瑞安"]="|ruian|",
 ["瑞昌"]="|ruichang|",
 ["瑞金"]="|ruijin|",
 ["瓦房店"]="|wafangdian|",
 ["界首"]="|jieshou|",
 ["登封"]="|dengfeng|",
 ["白城"]="|baicheng|",
 ["白山"]="|baishan|",
 ["白杨"]="|baiyang|",
 ["白银"]="|baiyin|",
 ["百色"]="|baise|",
 ["益阳"]="|yiyang|",
 ["盐城"]="|yancheng|",
 ["监利"]="|jianli|",
 ["盖州"]="|gaizhou|",
 ["盘州"]="|panzhou|",
 ["盘锦"]="|panjin|",
 ["眉山"]="|meishan|",
 ["石嘴山"]="|shizuishan|",
 ["石家庄"]="|shijiazhuang|",
 ["石河子"]="|shihezi|",
 ["石首"]="|shishou|",
 ["磐石"]="|panshi|",
 ["祁阳"]="|qiyang|",
 ["神木"]="|shenmu|",
 ["禄丰"]="|lufeng|",
 ["福安"]="|fuan|",
 ["福州"]="|fuzhou|",
 ["福泉"]="|fuquan|",
 ["福清"]="|fuqing|",
 ["福鼎"]="|fuding|",
 ["禹城"]="|yucheng|",
 ["禹州"]="|yuzhou|",
 ["秦皇岛"]="|qinhuangdao|",
 ["穆棱"]="|muleng|",
 ["简阳"]="|jianyang|",
 ["米林"]="|milin|",
 ["绍兴"]="|shaoxing|",
 ["绥化"]="|suihua|",
 ["绥芬河"]="|suifenhe|",
 ["绵竹"]="|mianzhu|",
 ["绵阳"]="|mianyang|",
 ["罗定"]="|luoding|",
 ["老河口"]="|laohekou|",
 ["耒阳"]="|leiyang|",
 ["聊城"]="|liaocheng|",
 ["肇庆"]="|zhaoqing|",
 ["肥城"]="|feicheng|",
 ["胡杨河"]="|huyanghe|",
 ["胶州"]="|jiaozhou|",
 ["腾冲"]="|tengchong|",
 ["自贡"]="|zigong|",
 ["舒兰"]="|shulan|",
 ["舞钢"]="|wugang|",
 ["舟山"]="|zhoushan|",
 ["芜湖"]="|wuhu|",
 ["苏州"]="|suzhou|",
 ["英德"]="|yingde|",
 ["茂名"]="|maoming|",
 ["茫崖"]="|mangya|",
 ["荆州"]="|jingzhou|",
 ["荆门"]="|jingmen|",
 ["草湖"]="|caohu|",
 ["荔浦"]="|lipu|",
 ["荣成"]="|rongcheng|",
 ["荥阳"]="|xingyang|",
 ["莆田"]="|putian|",
 ["莱州"]="|laizhou|",
 ["莱西"]="|laixi|",
 ["莱阳"]="|laiyang|",
 ["菏泽"]="|heze|",
 ["萍乡"]="|pingxiang|",
 ["营口"]="|yingkou|",
 ["葫芦岛"]="|huludao|",
 ["蒙自"]="|mengzi|",
 ["虎林"]="|hulin|",
 ["蚌埠"]="|bengbu|",
 ["蛟河"]="|jiaohe|",
 ["衡水"]="|hengshui|",
 ["衡阳"]="|hengyang|",
 ["衢州"]="|quzhou|",
 ["襄阳"]="|xiangyang|",
 ["西宁"]="|xining|",
 ["西安"]="|xian|",
 ["西昌"]="|xichang|",
 ["讷河"]="|nehe|",
 ["许昌"]="|xuchang|",
 ["诸城"]="|zhucheng|",
 ["诸暨"]="|zhuji|",
 ["调兵山"]="|diaobingshan|",
 ["贵港"]="|guigang|",
 ["贵溪"]="|guixi|",
 ["贵阳"]="|guiyang|",
 ["贺州"]="|hezhou|",
 ["资兴"]="|zixing|",
 ["资阳"]="|ziyang|",
 ["赣州"]="|ganzhou|",
 ["赤壁"]="|chibi|",
 ["赤峰"]="|chifeng|",
 ["赤水"]="|chishui|",
 ["辉县"]="|huixian|",
 ["辛集"]="|xinji|",
 ["辽源"]="|liaoyuan|",
 ["辽阳"]="|liaoyang|",
 ["达州"]="|dazhou|",
 ["迁安"]="|qianan|",
 ["运城"]="|yuncheng|",
 ["连云港"]="|lianyungang|",
 ["连州"]="|lianzhou|",
 ["通化"]="|tonghua|",
 ["通辽"]="|tongliao|",
 ["遂宁"]="|suining|",
 ["遵义"]="|zunyi|",
 ["遵化"]="|zunhua|",
 ["邓州"]="|dengzhou|",
 ["邛崃"]="|qionglai|",
 ["邢台"]="|xingtai|",
 ["那曲"]="|naqu|",
 ["邯郸"]="|handan|",
 ["邳州"]="|pizhou|",
 ["邵东"]="|shaodong|",
 ["邵武"]="|shaowu|",
 ["邵阳"]="|shaoyang|",
 ["邹城"]="|zoucheng|",
 ["邹平"]="|zouping|",
 ["郑州"]="|zhengzhou|",
 ["郴州"]="|chenzhou|",
 ["都匀"]="|duyun|",
 ["都江堰"]="|dujiangyan|",
 ["鄂尔多斯"]="|eerduosi|",
 ["鄂州"]="|ezhou|",
 ["酒泉"]="|jiuquan|",
 ["醴陵"]="|liling|",
 ["重庆"]="|chongqing|",
 ["金华"]="|jinhua|",
 ["金昌"]="|jinchang|",
 ["钟祥"]="|zhongxiang|",
 ["钦州"]="|qinzhou|",
 ["铁力"]="|tieli|",
 ["铁岭"]="|tieling|",
 ["铁门关"]="|tiemenguan|",
 ["铜仁"]="|tongren|",
 ["铜川"]="|tongchuan|",
 ["铜陵"]="|tongling|",
 ["银川"]="|yinchuan|",
 ["锡林浩特"]="|xilinhaote|",
 ["锦州"]="|jinzhou|",
 ["镇江"]="|zhenjiang|",
 ["长垣"]="|changyuan|",
 ["长春"]="|changchun|",
 ["长沙"]="|changsha|",
 ["长治"]="|changzhi|",
 ["长葛"]="|changge|",
 ["阆中"]="|langzhong|",
 ["阜康"]="|fukang|",
 ["阜新"]="|fuxin|",
 ["阜阳"]="|fuyang|",
 ["防城港"]="|fangchenggang|",
 ["阳春"]="|yangchun|",
 ["阳江"]="|yangjiang|",
 ["阳泉"]="|yangquan|",
 ["阿克苏"]="|akesu|",
 ["阿勒泰"]="|aleitai|",
 ["阿图什"]="|atushen|",
 ["阿尔山"]="|aershan|",
 ["阿拉尔"]="|alaer|",
 ["阿拉山口"]="|alashankou|",
 ["陆丰"]="|lufeng|",
 ["陇南"]="|longnan|",
 ["隆昌"]="|longchang|",
 ["随州"]="|suizhou|",
 ["雅安"]="|yaan|",
 ["集安"]="|jian|",
 ["雷州"]="|leizhou|",
 ["霍尔果斯"]="|huoerguosi|",
 ["霍州"]="|huozhou|",
 ["霍林郭勒"]="|huolinguolei|",
 ["霸州"]="|bazhou|",
 ["青岛"]="|qingdao|",
 ["青州"]="|qingzhou|",
 ["青铜峡"]="|qingtongxia|",
 ["靖江"]="|jingjiang|",
 ["靖西"]="|jingxi|",
 ["鞍山"]="|anshan|",
 ["韩城"]="|hancheng|",
 ["韶关"]="|shaoguan|",
 ["韶山"]="|shaoshan|",
 ["项城"]="|xiangcheng|",
 ["额尔古纳"]="|eerguna|",
 ["香格里拉"]="|xianggelila|",
 ["马尔康"]="|maerkang|",
 ["马鞍山"]="|maanshan|",
 ["驻马店"]="|zhumadian|",
 ["高安"]="|gaoan|",
 ["高密"]="|gaomi|",
 ["高州"]="|gaozhou|",
 ["高平"]="|gaoping|",
 ["高碑店"]="|gaobeidian|",
 ["高邮"]="|gaoyou|",
 ["鸡西"]="|jixi|",
 ["鹤壁"]="|hebi|",
 ["鹤山"]="|heshan|",
 ["鹤岗"]="|hegang|",
 ["鹰潭"]="|yingtan|",
 ["麻城"]="|macheng|",
 ["黄冈"]="|huanggang|",
 ["黄山"]="|huangshan|",
 ["黄石"]="|huangshi|",
 ["黄骅"]="|huanghua|",
 ["黑河"]="|heihe|",
 ["黔西"]="|qianxi|",
 ["齐齐哈尔"]="|qiqihaer|",
 ["龙井"]="|longjing|",
 ["龙南"]="|longnan|",
 ["龙口"]="|longkou|",
 ["龙岩"]="|longyan|",
 ["龙泉"]="|longquan|",
 ["龙港"]="|longgang|",
}
local function cityMatches(word,raw)
    for i=2,math.min(#word / 3 - 2,10) do
        local prefixes=cityPrefixes[word:sub(1,i*3)]
        if prefixes then
            local len=#raw-(#word / 3-i)
            if len>=2 and prefixes:find("|"..raw:sub(1,len).."|",1,true) then return true end
        end
    end
    return false
end
local street_ok, street_mix = pcall(require,"suishen_street_mix")
local ends = {["路"]="lu",["街"]="jie",["道"]="dao",["桥"]="qiao",["巷"]="xiang",
              ["弄"]="long",["里"]="li",["堤"]="di",["线"]="xian"}
local function streetEnd(word,raw)
    local ending = ends[word:sub(-3)]
    if ending and raw:sub(-#ending)==ending then return true end
    if word:sub(-6)=="胡同" and raw:sub(-6)=="hutong" then return true end
    return word:sub(-3)=="弄" and raw:sub(-4)=="nong"
end
local function loadLabels(raw,env,state)
    local ok,discovery=pcall(require,"suishen_discovery")
    state.labels=ok and discovery.street_labels and discovery.street_labels(env,raw) or {}
end
local function address(item,raw,env,state)
    if item.type ~= "suishen_lexicon" or item.start ~= 0 or item._end ~= #raw then return false end
    local word = item.text
    if #word < 9 or word:gsub("[\228-\233][\128-\191][\128-\191]","") ~= "" then return false end
    if #word >= 12 and street_ok and street_mix.lookup(raw) == word then return true end
    if env.limit==7 and streetEnd(word,raw) then
        if not state.labels then loadLabels(raw,env,state) end
        if state.labels[word] then return true end
    end
    if #word < 12 then return false end
    local letters = tails[word:sub(-3)]
    if not letters or not letters:find(raw:sub(-1),1,true) then return false end
    return #raw > #word / 3 and cityMatches(word,raw)
end
local function learned(item)
    local real = item:get_genuine()
    return not real or item.type:match("^user_") or real.type:match("^user_")
end
-- Only a full city spelling plus an independently indexed full street.
-- A street key has no reliable way to choose between duplicate labels.
-- Leave a matching first choice alone and use the existing order for ties.
local function citySpelled(word,raw)
    for n=2,math.min(#word/3-2,10) do
        local codes=cityPrefixes[word:sub(1,n*3)]
        if codes then
            for code in codes:gmatch("[a-z]+") do
                if #raw >= #code+3 and raw:sub(1,#code)==code then return true end
            end
        end
    end
    return false
end

-- An exact result may already be present as a native Rime sentence.
-- That changes its source, not its spelling. The same public lookup must
-- confirm its entire city and road before either source is eligible.
local section = {["东"]=true,["西"]=true,["南"]=true,["北"]=true,["中"]=true,
    ["一"]=true,["二"]=true,["三"]=true,["四"]=true,["五"]=true,["六"]=true,
    ["七"]=true,["八"]=true,["九"]=true}
local function extendedEnd(word,raw)
    if word:sub(-3)=="坊" then return raw:sub(-4)=="fang" end
    return word:sub(-3)=="段" and raw:sub(-4)=="duan"
        and section[word:sub(-6,-4)]==true
end

-- Only the Android inline translator builds this kind of mixed candidate.
-- It records a complete lower-case input and inserts one space each side.
-- A normal Rime sentence, including any native mixed text, is not eligible.
local function embeddedToken(text,raw)
    local left,token,right=text:match("^([\128-\255]+) ([A-Z][A-Z][A-Z]) ([\128-\255]+)$")
    if not token then return false end
    if left:gsub("[\228-\233][\128-\191][\128-\191]","")~=""
        or right:gsub("[\228-\233][\128-\191][\128-\191]","")~="" then return false end
    local key=token:lower()
    local start,finish=raw:find(key,1,true)
    if not start or start-1<#left/3 or #raw-finish<#right/3 then return false end
    return not raw:find(key,start+1,true)
end
-- Only a complete, unambiguous mixed city + street key can outrank
-- a generated sentence. Its trailing character alone does not prove
-- the sentence is a road. Keep dictionary and learned words untouched.
local function trailingToken(text,raw)
    local left,token=text:match("^([\128-\255]+) ([A-Z][A-Z][A-Z])$")
    if not token or #left<6 or left:gsub("[\228-\233][\128-\191][\128-\191]","")~="" then return false end
    local suffix=token:lower()
    return raw:sub(-3)==suffix and #raw-3>=#left/3 and raw:find(suffix,1,true)==#raw-2
end
local function firstStreet(list,raw,env,state)
    if env.limit~=7 or #list<2 or #raw<8 or #raw>32 or not street_ok
        or not env.engine.context:get_option("_suishen_street_first") then return end
    local a=list[1]
    local mixed=a.type=="suishen_inline_mixed"
    if (not mixed and a.type~="sentence") or a.start~=0 or a._end~=#raw
        or #a.text<6 or learned(a) then return end
    local old=a:get_genuine()
    if old.type~=a.type or old.start~=0 or old._end~=#raw or old.text~=a.text then return end
    if mixed then
        if not embeddedToken(a.text,raw) and not trailingToken(a.text,raw) then return end
    elseif a.text:gsub("[\228-\233][\128-\191][\128-\191]","")~="" then return end
    local label=street_mix.lookup(raw)
    if not label or label==a.text then return end
    for j=2,math.min(#list,7) do
        local b=list[j]
        if b.text==label then
            if b.start~=0 or b._end~=#raw or learned(b)
                or (b.type~="suishen_lexicon" and b.type~="sentence")
                or not (citySpelled(label,raw) or cityMatches(label,raw)) then return end
            local road=b:get_genuine()
            if road.type~=b.type or road.text~=label or road.start~=0 or road._end~=#raw then return end
            -- Never override a verified full spelling at the same key.
            if not state.labels then loadLabels(raw,env,state) end
            for name in pairs(state.labels) do if name~=label then return end end
            list[1],list[j]=b,a
            return
        end
    end
end

local function firstFullStreet(list,raw,env,state)
    if env.limit~=7 or #list<2 or #raw<8 or not street_ok
        or not env.engine.context:get_option("_suishen_street_first") then return end
    local a=list[1]
    local mixed=a.type=="suishen_inline_mixed"
    if (not mixed and a.type~="sentence") or a.start~=0 or a._end~=#raw or learned(a)
        or #a.text<6 then return end
    local g=a:get_genuine()
    if not g or (not mixed and g.type~="sentence") or g.type~=a.type or g.text~=a.text
        or g.start~=0 or g._end~=#raw then return end
    if mixed then
        if not embeddedToken(a.text,raw) then return end
    elseif a.text:gsub("[\228-\233][\128-\191][\128-\191]","")~="" then return end
    -- Do not open an index on ordinary phrases. In the all-native case,
    -- require a street suffix and a complete city spelling first.
    if not state.labels then
        local possible=false
        for j=2,math.min(#list,7) do
            local b=list[j]
            if (b.type=="sentence" or b.type=="suishen_lexicon")
                and b.start==0 and b._end==#raw
                and (streetEnd(b.text,raw) or extendedEnd(b.text,raw))
                and citySpelled(b.text,raw) then possible=true;break end
        end
        if not possible then return end
        loadLabels(raw,env,state)
    end
    if state.labels[a.text] or street_mix.lookup(raw) then return end
    for j=2,math.min(#list,7) do
        local b=list[j]
        if state.labels[b.text] then
            -- Ambiguous spellings do not justify moving a mixed sentence.
            if mixed and (next(state.labels)~=b.text or next(state.labels,b.text)) then return end
            -- Never skip a better-ranked verified spelling, even a protected one.
            if b.start~=0 or b._end~=#raw or learned(b)
                or (not streetEnd(b.text,raw) and not extendedEnd(b.text,raw))
                or not citySpelled(b.text,raw) then return end
            local road=b:get_genuine()
            if not road or (road.type~="suishen_lexicon" and road.type~="sentence")
                or road.type~=b.type or road.text~=b.text
                or road.start~=0 or road._end~=#raw then return end
            list[1],list[j]=b,a
            return
        end
    end
end
-- A street without a city can end in one initial. Require the exact
-- key AND surface spelling in the current enrichment shard. No prefix
-- expansion or added candidate. The release check enumerates this set.
local bareTail={["桥"]="q",["路"]="l",["道"]="d",["巷"]="x",["街"]="j",
                ["段"]="d",["同"]="t",["里"]="l",["弄"]="l",["坊"]="f"}
local function bareEligible(raw,word)
    if #raw<7 or #raw>28 or #word<9 or #word>30 or bareTail[word:sub(-3)]~=raw:sub(-1)
        or word:gsub("[\228-\233][\128-\191][\128-\191]","")~="" then return false end
    local h=0
    for i=1,#raw do h=(h*131+raw:byte(i))%128 end
    local ok,b=pcall(require,"suishen_parts_enrich_"..h)
    return ok and type(b)=="string" and b:find("|p"..raw.."="..word.."|",1,true)~=nil
end
local function bareStreet(list,raw,env)
    -- active() already excludes private input, ASCII, other schemes and edits.
    if env.limit~=7 or #list<3 or #list>7 or #raw>28 then return end
    local pos
    for i=2,#list do
        local item=list[i]
        if item.type=="suishen_lexicon" and item.start==0 and item._end==#raw
            and bareEligible(raw,item.text) then
            local real=item:get_genuine()
            if pos or not real or real.type~=item.type or real.text~=item.text
                or real.start~=0 or real._end~=#raw then return end
            pos=i
        end
    end
    if not pos or pos<=2 then return end
    local word=list[pos].text
    local eligible={}
    for i,item in ipairs(list) do
        if i~=pos and item.text==word then return end
        if i>1 and i<pos and not learned(item) then
            if item.type=="suishen_lexicon" then return end
            if not streetEnd(item.text,raw) then eligible[#eligible+1]=i end
        end
    end
    local moved=list[pos]
    for j=#eligible,1,-1 do
        local k=eligible[j]
        list[pos]=list[k]
        pos=k
    end
    list[pos]=moved
end
local function emit(list,raw,env,state)
    if #raw<7 then
        state.added=short.offer(list,raw,env)
        for i=1,#list do yield(list[i]) end
        return
    end
    -- Discovery supports up to 40 letters. Beyond the old mixed limit
    -- inspect the first page only. Never enable mixed reordering there.
    if #raw>32 then
        firstFullStreet(list,raw,env,state)
        for i=1,#list do yield(list[i]) end
        return
    end
    -- No item is added or discarded. Reserve the first position and every
    -- user slot. Within the remaining positions preserve each group's order.
    local positions,roads,normal = {},{},{}
    for i=2,#list do
        local item = list[i]
        if not learned(item) then
            local exact=address(item,raw,env,state)
            -- A native homophone that already ends in this street suffix
            -- must not be crowded off its page by public alternatives.
            local reserve=env.limit==7 and not exact and streetEnd(item.text,raw)
            if not reserve then
                positions[#positions+1] = i
                local target = exact and roads or normal
                target[#target+1] = item
            end
        end
    end
    if #roads > 0 then
        for i,n in ipairs(positions) do list[n] = roads[i] or normal[i-#roads] end
    end
    firstStreet(list,raw,env,state)
    firstFullStreet(list,raw,env,state)
    bareStreet(list,raw,env)
    if #raw<=11 then state.added=short.offer(list,raw,env) end
    for i=1,#list do yield(list[i]) end
end
function M.func(input,env)
    if not active(env) or env.limit < 3 or env.limit > 9 then
        for item in input:iter() do yield(item) end
        return
    end
    local first,finished,state,limit = {},false,{},env.limit
    local raw = env.engine.context.input
    for item in input:iter() do
        if finished then
            if not short.duplicate(item,raw,state.added) then yield(item) end
        else
            first[#first+1] = item
            if #first == limit then
                -- The lookup can queue exact alternatives at slots 8..10.
                -- Read those only once for an actual collision. Keep the
                -- first and all learned slots fixed, including after slot 7.
                local hits = 0
                if limit == 7 then
                    for i=2,7 do
                        if #raw<=32 and first[i].type=="suishen_lexicon" and #raw>=7 and not learned(first[i])
                           and address(first[i],raw,env,state) then hits=hits+1 end
                    end
                end
                if hits >= 2 then limit=10
                else
                    emit(first,raw,env,state)
                    finished = true
                end
            end
        end
    end
    if not finished then emit(first,raw,env,state) end
end
return M
