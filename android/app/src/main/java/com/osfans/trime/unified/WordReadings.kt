// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Generated from the bundled Rime Ice base and character dictionaries.
 * Two Han characters followed by their two initials. Search without a heap of strings.
 * Only affects an optional shortcut suggestion. Manual letters always take precedence.
 */
internal object WordReadings {
    private const val PAIRS = "一匙yc一弹yt一校yj一系yx一耙yp七重qc万乘ws万俟mq万重wc三藏sz三重sc上行sx上邪sy下行xx不盛bs不省bx不行bx不阿be与系yx与调yt与重yc丑行cx专行zx世系sx业系yx业重yc东埔dp东涌dc东莞dg东行dx丢车dj两重lc个系gx丰盛fs临行lx丹参ds举行jx久盛js么行mx义行yx之行zx乐上ys乐下yx乐专yz乐之yz乐会yh乐作yz乐元yy乐创yc乐制yz" +
        "乐剧yj乐友yy乐句yj乐台yt乐史ys乐喷yp乐器yq乐团yt乐坊yf乐坛yt乐声ys乐姓yx乐学yx乐官yg乐师ys乐府yf乐律yl乐户yh乐手ys乐教yj乐文yw乐曲yq乐格yg乐欣yx乐正yz乐段yd乐毅yy乐池yc乐沙ys乐清yq乐理yl乐电yd乐盒yh乐盲ym乐神ys乐章yz乐舞yw乐茶yc乐评yp乐试ys乐课yk乐谱yp乐进yj乐迷ym乐队yd乐音yy乐风yf乜姓nx九重jc乞降qx" +
        "也行yx习系xx乡长xz书系sx书长sz买行mx乱弹lt乱行lx乳臭rx争拗zn争朝zz争行zx事重sc事长sz二乐ey二重ec亏折ks云系yx云裳yc井宿jx亢宿kx交恶jw交系jx产系cx产重cc京藏jz亭长tz亲率qs人行rx仇姓qx仇英qy今朝jz从系cx他长tz付系fx仙乐xy代行dx令系lx以行yx以调yt仰给yj件系jx价系jx份系fx仿行fx会专kz会弹ht会稽kj会系hx会行hx" +
        "会计kj会长hz传略zl传记zj传赞zz估系gx伴乐by伺奉sf伺弄sn伺服sf伺机sj伺隙sx伽利jl伽蓝ql伽陀qt位系wx住行zx体系tx体行tx何调ht佛乐fy佛系fx作系zx你行nx使系sx例行lx侠传xz侧棱zl侧歪zw便佞pn俗乐sy保车bj保长bz信系xx修行xx俸给fj倒行dx倔强jj倥侗kt偏裨pp偕行xx做调zt偲偲ss偶校oj储系cx像系xx僬侥jy元参ys兄长xz先行xx" +
        "光栅gs党参ds入系rx入藏rz全盛qs全系qx八重bc公系gx六重lc兰埔lp共行gx关卡gq关系gx兴盛xs兵长bz兼行jx兽行sx内埔np内省nx再行zx军乐jy军埔jp冰系bx冲卡cq冲调ct冷系lx冷轧lz准系zx几重jc凤埔fp凭槛pj凯茜kx出系cx出行cx出调ct击乐jy击行jx刀镡dx分系fx刊行kx划行hx列传lz刘禅ls初调ct判长pz刨去pq刨土pt刨地pd刨坑pk刨开pk" +
        "刨根pg刨洞pd刨活ph刨除pc刨食ps别系bx别行bx制系zx刹那cn刺参cs前传qz前藏qz前行qx剿说cs力系lx劝降qx务系wx务长wz劣行lx动弹dt动系dx动调dt动重dc助系zx助长zz励行lx势磅sp勘校kj匀调yt包宿bx化系hx北埔bp北行bx匙子cz区姓ox区星ox区系qx区长qz千乘qs半宿bx华盛hs协调xt卒中cz单县sx单姓sx单某sm卖解mx南无nm南行nx占便zp" +
        "卡具qj卡在qz卡壳qk卡脖qb卫藏wz印行yx危宿wx即行jx却系qx厂长cz厅长tz厉行lx压折ys压系yx压蔓yw厌恶yw厦大xd厦滘xj厦航xh厦门xm县长xz参商ss参宿sx参杞sq参果sg参校cj参汤st参苓sl参茶sc参茸sr参薯ss双系sx双行sx双重sc反弹ft反扒fp反省fx发系fx发行fx取行qx受禅ss受降sx古乐gy古刹gc句丽gl句町gd另行lx另辟lp叨光tg叨扰tr" +
        "叨教tj召陵sl可恶kw可行kx可调kt史乘ss史系sx右行yx叶韵xy号系hx司长sz吁求yq吁请yq各系gx合系hx合行hx同系tx名刹mc名系mx后传hz后行hx吐蕃tb吐谷ty向系xx吒重zc吓罪hz吓阻hz吟哦ye吡咯bl否卦pg启行qx吸系xx吹弹ct员峤yq员长yz周行zx呼吁hy咖喱gl咯出kc咯痰kt咯血kx品系px响乐xy响系xx哕哕hh哨卡sq唼喋sz商系sx商贾sg啴啴tt" +
        "善行sx喜恶xw嗒丧ts嗒然tr嗯行ex器乐qy器系qx噶厦gx四重sc回弹ht回重hc回鹘hh团藏tz团长tz园长yz国乐gy图便tp圈养jy圈牛jn圈牢jl圈猪jz圈羊jy圈肥jf圈舍js圜丘yq土系tx土长tz在厦zx在系zx圩场xc圩市xs圩日xr圩期xq圩镇xz地壳dq地系dx地藏dz场长cz均系jx坦率ts型系xx垌冢tz埔上ps埔军pj埔区pq埔大pd埔寨pz埔田pt埔边pb塔刹tc" +
        "增长zz墨系mx墨翟md壁宿bx士乐sy士长sz壮行zx声乐sy壳斗qd壳牌qp处长cz复系fx外埔wp外禅ws外系wx外长wz夜行yx大匙dc大宛dy大盛ds大系dx大藏dz大辟dp天姥tm天行tx天辟tp太便tp太阿te夯货bh失调st头攒tc奇偶jo奇变jb奇数js奇零jl奉行fx奎宿kx奏乐zy奖盛js女红ng好吖hy如行rx始行sx姓乐xy姓乜xn姓仇xq姓宓xm姓曾xz姓查xz姓盛xs" +
        "姓解xx姥鲨ms威吓wh娄宿lx媞媞tt嫌恶xw嫡系dx嬛传hz子系zx字系zx存系cx孝行xx季调jt孤行gx学系xx学长xz安系ax宕昌tc宗盛zs官长gz定系dx宛马ym宝刹bc宝幢bc宝藏bz实行sx审校sj室宿sx室长sz害行hx家系jx家行jx家长jz宿儿xe富贾fg察长cz对便dp导系dx封咯fl封禅fs将系jx将行jx尉犁yl尉迟yc尊长zz小传xz小匙xc小埔xp小曾xz尔系ex" +
        "就行jx尼系nx尾宿wx尿泡sp尿系nx尿脬sp局调jt局长jz屈戌qq屏住bz屏弃bq屏息bx屏斥bc屏气bq屏着bz屏绝bj屏营by屏迹bj屏退bt屏除bc属垣zy属望zw履行lx屯卦zg屯长tz山泊sp山系sx山行sx岗卡gq岩系yx岭峤lq崆峒kt崇阿ce川藏cz州行zx州长zz巡行xx巡长xz工长gz左传zz左行zx巨贾jg巫行wx市石sd市长sz布泊bp师长sz常行cx帽圈mj干系gx" +
        "平券px平盛ps平行px年长nz并行bx广辟gp库系kx应调yt店长dz府行fx度系dx庭长tz建厦jx开行kx开辟kp弄堂lt式系sx引吭yh张宿zx弦乐xy弹上ts弹下tx弹不tb弹了tl弹入tr弹出tc弹到td弹力tl弹劾th弹升ts弹压ty弹去tq弹反tf弹吉tj弹响tx弹唱tc弹回th弹奏tz弹好th弹完tw弹屏tp弹开tk弹弹tt弹得td弹性tx弹拨tb弹指tz弹掉td弹曲tq弹框tk" +
        "弹泪tl弹球tq弹琴tq弹窗tc弹筝tz弹簧th弹腿tt弹舌ts弹词tc弹起tq弹跳tt弹过tg弹进tj弹钢tg弹音ty强盛qs强行qx归省gx归降gx当给dj当调dt录系lx彼长bz径行jx很便hp很拗hn很行hx律系lx律行lx徐盛xs徐行xx徒长tz微行wx微调wt德系dx德行dx心宿xx心盛xs心系xx必行bx忒便tp快行kx态系tx怔忪zz怕咯pl急行jx性系xx性调xt怨恶yw怨艾yy" +
        "恐吓kh恫吓dh息系xx恶劳wl恶痛wt恶行ex悬系xx情系qx惩艾cy想长xz愈系yx意行yx愚戆yz慎行sx慢行mx憎恶zw戆直zz成宿cx成长cz我系wx我行wx我调wt我长wz戛纳gn所恶sw所系sx所行sx扁舟pz手弹st才行cx扒手ps扒窃pq扒糕pg扒肉pr扒草pc扒鸡pj打扒dp执拗zn执行zx投降tx折本sb折秤sc折耗sh折行zx折钱sq抢行qx报系bx抨弹pt拉纤lq拖沓tt" +
        "拖行tx拗不nb拗劲nj拗折as招降zx拟系nx拱券gx拳参qs拾行sx持系cx指弹zt挝挞zt挝鼓zg挥系hx换系hx探长tz控系kx推行tx掸邦sb提溜dl提防df援藏yz摄行sx撑系cx播系bx撮子zz操行cx擦系cx攒动cd攒射cs攒尖cj攒底cd攒机cj攒盒ch攒眉cm攒簇cc攒聚cj攒集cj支系zx收降sx放系fx放行fx政行zx政长zz教长jz数系sx整宿zx整蔓zw文系wx文蛤wg" +
        "斗宿dx断系dx断调dt断重dc新系xx方行fx於菟wt施行sx旁系px旅行lx旅长lz旋弹xt族乐zy族长zz无阿me日系rx日行rx旺盛ws昌盛cs明系mx易系yx易行yx星宿xx星系xx是咯sl是喔so昳丽yl昴宿mx晶系jx暂行zx暖系nx暴行bx曝晒ps曝气pq曝衣py曝露pl更便gp更盛gs更行gx曾仕zs曾培zp曾姓zx曾孙zs曾家zj曾巩zg曾庄zz曾庆zq曾某zm曾毅zy曾炜zw" +
        "曾率cs曾祖zz曾都zd曾钊zz曾铸zz曾黎zl最盛zs月氏yz有弹yt有朝yz有盛ys有系yx服系fx朝一zy朝九zj朝夕zx朝思zs朝日zr朝晖zh朝暮zm朝曦zx朝朝zz朝桐zt朝歌zg朝比zb朝气zq朝田zt朝荣zr朝霞zx朝露zl期年jn期行qx未行wx本系bx术系sx术赤zc朱行zx机系jx机长jz杀降sx杂沓zt杂系zx权行qx村长cz杓兰sl杓蛤sg杓鹬sy杜泊dp来咯ll杵乐cy" +
        "极盛js极行jx极调jt构调gt析系xx枚乘ms枞阳zy枸橼jy枸溶jr柜柳jl查升zs查姓zx查系cx查良zl查重cc柬埔jp柳宿lx栅极sj栅格sg标系bx栎阳yy栏楯ls栖栖xx校书js校准jz校勘jk校场jc校对jd校射js校样jy校核jh校次jc校正jz校注jz校测jc校点jd校直jz校稿jg校行xx校订jd校长xz校阅jy校雠jc校验jy株系zx根系gx格便gp桂埔gp桂系gx梦行mx" +
        "械系xx梵刹fc梵行fx检校jj棚圈pj森系sx棽棽ss楞伽lq楯柱sz楯栏sl楯槛sj楯轩sx楷树js槁暴gp槛车jc横行hx次长cz欧泊op欧系ox欲行yx欸乃an欻一cy欻啦cl欻地cd欻欻cc欻的cd款识kz歌系gx歌行gx歙然xr止行zx正传zz正盛zs正系zx正行zx正调zt步行bx武藏wz死咯sl死校sj殖系zx殷盛ys母系mx毕宿bx氐宿dx气盛qs气系qx气调qt水泊sp水系sx" +
        "水行sx求降qx汉盛hs汉藏hz汞齐gj汤匙tc汤汤ss沌口zk沌河zh沌阳zy沓乱tl沓杂tz沓来tl沙参ss沙咀sz沙埔sp没长mz河涌hc河系hx治行zx泊子pz泌系mx泌阳by法系fx法藏fz法行fx法重fc注会zk泷冈sg泷水ss洋参ys洪洞ht活校hj派系px流系lx流行lx测系cx济系jx济行jx浒传hz浒浦xp浒湾xw浔埔xp浚县xx海参hs消长xz涡河gh涡阳gy涴市ys深恶sw" +
        "深省sx混行hx渐行jx渐长jz湖泊hp湖长hz溃脓hn源系yx滋长zz滑行hx滚乐gy滚轧gz滤系lx演系yx潏河jh潜行qx澄沙ds澄粉df澄面dm澹台tt瀑河bh火系hx灵长lz炽盛cs烦恶fw热系rx热轧rz烹调pt煤系mx照系zx燕乐yy爬行px父系fx牛圈nj牛宿nx牛扒np牛轧ng牧畜mx物系wx牵系qx特调tt犍为qw犬系qx狗刨gp狗系gx独行dx独辟dp狱长yz猪圈zj猪扒zp" +
        "猫系mx玄刹xc玄参xs玄蛤xg率众sz率作sz率先sx率兵sb率军sj率团st率地sd率尔se率师ss率常sc率性sx率然sr率直sz率真sz率调lt率部sb率队sd率领sl环伺hs环系hx环行hx现行xx班长bz琅邪ly理系lx瑜伽yj瑱圭zg瓜蔓gw瓦弄wl甜系tx生系sx生行sx生长sz用系yx由行yx由重yc甲长jz电系dx町畦tq画传hz畅行cx畜养xy畜圈cj畜牧xm略调lt番乐fy" +
        "番禺py疗系lx疟子yz疫系yx疫调yt疯咯fl疯长fz疲沓pt疾行jx痛恶tw痴长cz白参bs白术bz百乘bs百盛bs皋陶gy盐埔yp盘行px盛世ss盛举sj盛乐sl盛事ss盛产sc盛京sj盛会sh盛传sc盛典sd盛况sk盛名sm盛唐st盛壮sz盛夏sx盛大sd盛姓sx盛季sj盛实ss盛宠sc盛宴sy盛峰sf盛年sn盛开sk盛德sd盛怒sn盛情sq盛意sy盛时ss盛昌sc盛景sj盛暑ss盛服sf" +
        "盛极sj盛气sq盛的sd盛筵sy盛行sx盛衰ss盛装sz盛观sg盛誉sy盛赞sz盛销sx盛顿sd盛颜sy盛馔sz盟长mz直率zs直系zx直行zx相率xs相长xz省亲xq省墓xm省察xc省思xs省视xs省身xs省长sz看行kx真系zx真行zx督率ds知行zx石券sx石幢sc矿长kz码重mc砉然xr砖券zx确系qx磅礴pb示系sx礼乐ly社长sz票系px禁系jx禁行jx禅位sw禅让sr福埔fp种系zx" +
        "科盛ks科系kx科长kz秘鲁bl秦宓qm秦桧qh秽行hx程系cx税卡sq税调st稽首qs空调kt穿行cx窃行qx窥伺ks立传lz立行lx站系zx站长zz章行zx童参ts端行dx竹耙zp笃行dx等衰dc筑系zx策调ct筠连jl箕宿jx算系sx管乐gy管系gx米茄mj粗率cs粗调ct粪耙fp粮囤ld精校jj精调jt精辟jp系上xs系主xz系亲xq系人xr系信xx系内xn系刊xk系列xl系到xd系制xz" +
        "系卡xk系史xs系名xm系啊xa系囚xq系地xd系型xx系子xz系学xx系实xs系密xm系小xx系工xg系建xj系式xs系心xx系念xn系恋xl系我xw系所xs系指xz系数xs系方xf系有xy系模xm系点xd系狱xy系由xy系电xd系的xd系站xz系结xj系统xt系缚xf系网xw系群xq系花xh系认xr系词xc系谱xp系资xz系起xq系运xy系邮xy系里xl系铃xl系问xw索系sx紧卡jq繁峙fs" +
        "繁盛fs红参hs纤夫qf纤绳qs约行yx纪传jz纪行jx纳降nx纶巾gj线系xx经传jz经幢jc经系jx经行jx绕行rx给予jy给事js给付jf给侧jc给养jy给排jp给水js给率jl给量jl络系lx统率ts维系wx缓行hx编校bj缮校sj罗刹lc罪行zx署长sz羊圈yj美系mx羞恶xw群系qx羹匙gc羽裳yc翼宿yx者行zx而行ex耙匀py耙土pt耙子pz耙开pk耙梳ps职行zx联弹lt联系lx" +
        "肆行sx股长gz育系yx胃宿wx胸脯xp能乐ny能系nx能行nx脑卒nc脑系nx脖颈bg脯子pz腊叶xy腌臜az腿折ts膀了pl膀肿pz膀胱pg膝行xx膻中dz臧否zp自传zz自省zx自给zj自艾zy自行zx自见zx自调zt至沓zt舟行zx航系hx航行hx船长cz艇长tz良行lx色系sx芋参ys芘芣pf花朝hz花盛hs花蛤hg花行hx苍术cz苕溪tx苦参ks苦行kx英传yz茁长zz茂盛ms范行fx" +
        "茅埔mp茶匙cc草率cs草系cx草耙cp荚蛤jg荥经yj药匙yc荸荠bq莘庄xz莞东gd莞城gc莞市gs莞式gs莫邪my菀勃yb菀枯yk菀菀yy菜系cx萌系mx营行yx营长yz萦系yx葛覃gt董埔dp蒙藏mz蔓儿we蔚县yx蔚山ys薪给xj藏东zd藏传zc藏公zg藏军zj藏北zb藏区zq藏医zy藏南zn藏历zl藏原zy藏圣zs藏学zx藏布zb藏戏zx藏旅zl藏族zz藏明zm藏服zf藏民zm藏狐zh" +
        "藏独zd藏獒za藏王zw藏红zh藏线zx藏羚zl藏胞zb藏自zz藏药zy藏菩zp藏蓝zl藏袍zp藏语zy藏铁zt藏青zq藏饰zs藏香zx藏马zm藏高zg藤蔓tw虚宿xx虾涌xc蛇传sz蛇行sx蛤壳gk蛤蚧gj蛤蜊gl蛮行mx蜗行wx蜡祭zj蝤蛑ym融系rx螵蛸px血泊xp行万xw行不xb行个xg行中xz行为xw行主xz行举xj行么xm行义xy行之xz行乞xq行了xl行事xs行于xy行云xy行交xj" +
        "行令xl行价xj行任xr行使xs行侠xx行俏xq行修xx行健xj行僧xs行党xd行公xg行其xq行军xj行决xj行凶xx行分xf行刑xx行判xp行到xd行制xz行刺xc行前xq行力xl行办xb行功xg行动xd行包xb行化xh行医xy行协xx行口xk行合xh行后xh行吗xm行吟xy行吧xb行呀xy行呗xb行员xy行唐xt行商xs行啦xl行善xs行嘛xm行嘞xl行器xq行囊xn行国xg行在xz行处xc" +
        "行备xb行复xf行天xt行头xt行好xh行委xw行婚xh行孝xx行安xa行官xg行实xs行审xs行宣xx行宫xg行将xj行尸xs行局xj行干xg行平xp行年xn行库xk行度xd行径xj行得xd行志xz行性xx行总xz行恶xe行成xc行我xw行房xf行手xs行执xz行批xp行报xb行拍xp行拘xj行探xt行措xc行改xg行政xz行故xg行效xx行教xj行文xw行斗xd行方xf行旅xl行日xr行时xs" +
        "行星xx行曲xq行期xq行权xq行李xl行条xt行板xb行标xb行案xa行检xj行棋xq行楷xk行横xh行歌xg行止xz行死xs行殇xs行比xb行流xl行测xc行添xt行渐xj行灶xz行版xb行物xw行状xz行猎xl行环xh行生xs行病xb行登xd行的xd行省xs行着xz行知xz行研xy行礼xl行社xs行禁xj行程xc行空xk行窃xq行竞xj行端xd行笔xb行管xg行箧xq行线xx行细xx行统xt" +
        "行署xs行考xk行者xz行聘xp行能xn行脚xj行腔xq行至xz行舟xz行船xc行色xs行节xj行草xc行营xy行董xd行藏xc行街xj行装xz行西xx行解xj行计xj行设xs行证xz行诈xz行诉xs行试xs行语xy行谈xt行费xf行贾xg行贿xh行赏xs行走xz行起xq行趋xq行路xl行踪xz行车xc行轨xg行辕xy行辩xb行过xg行运xy行近xj行进xj行迹xj行通xt行速xs行逮xd行道xd" +
        "行都xd行酒xj行量xl行销xx行队xd行难xn行音xy行顺xs行馆xg行驶xs行骗xp补给bj表率bs表系bx装系zx装调zt裨将pj西乐xy西藏xz西行xx西镐xh要调yt覃思ts覆校fj观调gt规行gx视系sx角宿jx觜宿zx解姓xx解宝xb解数xs解珍xz解调jt解马xm言行yx警系jx警长jz计系jx计长jz议系yx议长yz讯系xx讲系jx设卡sq设系sx证系zx评传pz评弹pt诈行zx" +
        "诈降zx诉调st译系yx试咯sl试系sx试行sx话系hx询系xx该系gx语系yx诱降yx请降qx诸行zx课长kz谁行sx调下tx调个tg调为tw调亮tl调价tj调伏tf调休tx调会th调低td调侃tk调停tt调光tg调养ty调准tz调减tj调制tz调剂tj调匀ty调协tx调压ty调参tc调发tf调口tk调各tg调员ty调味tw调和th调唆ts调啥ts调嘴tz调器tq调图tt调处tc调大td调好th" +
        "调委tw调安ta调小tx调峰tf调幅tf调序tx调弄tn调弦tx调强tq调得td调心tx调快tk调息tx调情tq调戏tx调成tc调护th调挡td调控tk调摄ts调教tj调整tz调料tl调暗ta调校tj调正tz调气tq调汁tz调治tz调温tw调焦tj调班tb调理tl调琴tq调病tb调皮tp调着tz调矮ta调笑tx调系tx调级tj调经tj调维tw调羹tg调能tn调色ts调节tj调薪tx调行th调表tb" +
        "调解tj调设ts调试ts调课tk调谐tx调谑tx调资tz调车tc调适ts调速ts调酒tj调降tj调雨ty调零tl调音ty调频tp谋长mz谱系px谷浑yh贝茜bx负盛fs财会ck财长cz败行bx费系fx费行fx贾人gr贾祸gh贾竖gs赂行lx资行zx赢咯yl走咯zl走行zx赴藏fz赶圩gx起圈qj趁圩cx越行yx趑趄zj趱行zx趾行zx跑解px跖行zx跛行bx路系lx践行jx踪系zx蹄行tx蹊径xj" +
        "躬行gx车系cx轧制zz轧卷zj轧差gc轧朋gp轧机zj轧板zb轧糖gt轧账gz轧辊zg轧钢zg转系zx轮系lx轴系zx轸宿zx轻弹qt轻率qs轻系qx辆行lx辑系jx输系sx辞行cx辟为pw辟了pl辟兵pb辟出pc辟地pd辟建pj辟的pd辟谣py辟蹊px边卡bq辽参ls达浒dx过盛gs运盛ys运行yx还行hx进给jj进藏jz进行jx远行yx连属lz连长lz退省tx退行tx送系sx送行sx逆行nx" +
        "透辟tp通宿tx通系tx通行tx速行sx速长sz造系zx逸恶yw遂行sx道系dx道藏dz道长dz遗送ws遥调yt遵行zx那伽nj邪行xx部长bz都行dx酋长qz配乐py配系px酬酢cz释藏sz里堡lp里弄ll重上cs重下cx重临cl重为cw重传cc重估cg重修cx重做cz重写cx重出cc重刊ck重划ch重制cz重刷cs重刻ck重升cs重午cw重印cy重叙cx重叠cd重合ch重名cm重启cq重命cm" +
        "重唱cc重回ch重围cw重圆cy重塑cs重复cf重天ct重夺cd重奏cz重婚ch重孙cs重定cd重审cs重庆cq重建cj重张cz重弹ct重归cg重录cl重抄cc重投ct重报cb重拍cp重拨cb重拾cs重挂cg重振cz重捕cb重掌cz重排cp重提ct重播cb重数cs重整cz重新cx重施cs重映cy重来cl重构cg重标cb重校cj重样cy重根cg重楼cl重檐cy重氮cd重沓ct重泉cq重洋cy重洗cx" +
        "重涂ct重温cw重游cy重演cy重燃cr重版cb重玩cw重现cx重瓣cb重申cs重画ch重看ck重睑cj重睹cd重瞳ct重码cm重磨cm重算cs重组cz重绘ch重续cx重编cb重置cz重耳ce重聚cj重茧cj重茬cc重获ch重行cx重见cj重订cd重议cy重讲cj重访cf重译cy重试cs重说cs重贴ct重赛cs重走cz重蹈cd重返cf重连cl重述cs重造cz重逢cf重遇cy重鉴cj重钢cg重铸cz" +
        "重门cm重阳cy重降cj重霄cx重韵cy重领cl野乘ys量系lx量调lt金匮jg钉耙dp铅山ys铜臭tx铜钿tt销行xx锕系ax锻轧dz镇长zz镐京hj镧系lx长上zs长个zg长亲zq长们zm长会zh长兄zx长出zc长刺zc长办zb长助zz长势zs长历zl长史zs长叶zy长吏zl长啥zs长因zy长在zz长大zd长女zn长好zh长姊zz长姐zj长嫂zs长孙zs长学zx长官zg长室zs长对zd长幅zf" +
        "长幼zy长开zk长得zd长态zt长性zx长成zc长房zf长才zc长斑zb长最zz长模zm长残zc长没zm长满zm长潜zq长激zj长点zd长牙zy长环zh长男zn长疮zc长痘zd长盛cs长着zz长知zz长类zl长素zs长繁zf长级zj长经zj长缓zh长老zl长者zz长肉zr长股zg长肥zf长胖zp长膘zb长芽zy长茧zj长草zc长蛆zq长见zj长记zj长负zf长起zq长趋zq长辈zb长进zj长速zs" +
        "长醭zb长错zc长霉zm长高zg长齐zq闭系bx闯卡cq闻系wx阇梨sl阏与yy阏氏yz阑槛lj队长dz防系fx阳盛ys阳系yx阻吓zh阻系zx阿堵ed阿弥em阿意ey阿结ej阿胶ej阿谀ey阿附ef陂陀pt附识fz际行jx降伏xf降妖xy降将xj降敌xd降服xf降系jx降臣xc降表xb降顺xs降魔xm降龙xl限行xx院系yx院长yz险系xx陶行tx陶鬲tl隆盛ls隔宿gx障系zx难行nx雪参xs" +
        "雪茄xj霓裳nc露茜lx青埔qp青藏qz非行fx鞭鞘bs韩系hx音乐yy音系yx韶乐sy顺行sx颁行bx预行yx预调yt颈儿ge颉颃xh频调pt风盛fs风系fx风调ft飒沓st飞行fx饯行jx饸饹hl饹馇gz饼铛bc馆长gz馈系kx首长sz马圈mj马行mx马解mx驮子dz驰行cx驴行lx骑行qx骗行px骠勇py骠骑pq骨殖gs高句gg高弹gt高盛gs鬼宿gx鲁藏lz鳃耙sp鸟蛤ng鸡扒jp鸡脯jp" +
        "鸭脯yp鹄的gd鹅行ex鹘鹰hy麇集qj黄埔hp黄陂hp鼎盛ds鼓乐gy鼠蹊sx龙系lx龙行lx龟兹qc龟裂jl"

    private fun find(left: Char, right: Char, target: Int): Char? {
        var lo = 0
        var hi = PAIRS.length / 4 - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val offset = mid * 4
            val a = PAIRS[offset]
            val b = PAIRS[offset + 1]
            when {
                left < a || left == a && right < b -> hi = mid - 1
                left > a || left == a && right > b -> lo = mid + 1
                else -> return PAIRS[offset + target + 2]
            }
        }
        return null
    }

    fun at(text: String, index: Int, first: Map<Char, Char>): Char? {
        val c = text[index]
        val common = first[c] ?: return null
        val left = if (index == 0) null else find(text[index - 1], c, 1)
        val right = if (index + 1 == text.length) null else find(c, text[index + 1], 0)
        return when {
            left == null || left == common -> right ?: common
            right == null || right == common || right == left -> left
            else -> common
        }
    }
}
