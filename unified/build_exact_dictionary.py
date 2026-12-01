#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Generate full-spelling lookup tables from verified public snapshots."""

from argparse import ArgumentParser
from collections import Counter, defaultdict
from csv import DictReader
from hashlib import sha256
from io import StringIO, TextIOWrapper
from itertools import zip_longest
import json
from pathlib import Path
import re
from zipfile import ZipFile

from build_dictionary import WANXIANG, WANXIANG_TABLES, dictionary_rows, reading_validator, wanxiang_rows
from expand_dictionary import word_key, xiaohe_algebra
from prepare import (
    ICE_EXT, ICE_READING_CORRECTIONS, digest, exact_prefix_completions, remove_incorrect_ice_readings, save, verify,
)


BASE_REVISION = "92b32292f36285a8ddf98efcfb8b371fddc0b225"
BASE_SHA256 = "f135f743e26f5fc1bba788eae89de0137ccfdbdb4aaebb6579d7c71f77745cf2"
RIME = "assets/rime/"
NAME = "suishen_exact_words"
TOPICS = {
    "diming": ("places", 640, ("自治州", "街道", "苏木", "群岛", "水库", "山脉", "乡", "镇", "村")),
    "wuzhong": ("species", 640, ("鳅", "鲤", "鲷", "鳗", "鳟", "蕨", "蝶", "鸢", "鸥", "鹦鹉", "杜鹃", "睡莲")),
}
EXTENSION_TOPICS = {
    "diming": (
        "transport_and_places", 720,
        ("车站", "客运站", "轨道站", "停车场", "服务区", "渡口", "码头", "港口", "半岛", "河口", "峡谷",
         "海湾", "古镇", "飞机场", "高铁站", "公园", "植物园", "体育馆", "博物馆", "水族馆", "步行街", "林场", "湿地"),
    ),
    "wuzhong": (
        "plants_and_trees", 320,
        ("茉莉", "枫", "桦", "芍药", "玉兰", "木兰", "栎", "蔷薇", "山茶", "杜鹃", "百合", "牡丹",
         "松", "柏", "榆", "杨", "榕", "榉", "槭", "棠", "桑", "柳", "油茶", "栀子", "茶藨子", "茶花", "兰",
         "乌桕", "樟", "柿", "悬铃木", "椴", "槐", "桧", "木槿", "忍冬", "黄栌", "凤凰木", "乌木"),
    ),
}
BETA47_TOPICS = {
    "diming": (
        "parks_and_landmarks", 230,
        ("公园", "植物园", "体育馆", "博物馆", "美术馆", "文化馆", "科技馆", "图书馆", "纪念馆",
         "风景区", "自然保护区", "古城", "古塔", "天文台", "观景台", "广场", "会展中心",
         "书院", "胡同", "古道", "农场", "寺", "瀑布", "观景亭"),
    ),
    "yixue": (
        "clinical_terms", 180,
        ("综合征", "症候群", "水肿", "反射", "检查", "切面", "成像", "障碍", "损伤", "内膜",
         "狭窄", "分支", "移位", "异常", "位点", "试验", "化生", "血栓", "关节炎", "失调", "萎缩",
         "曲张", "骨折", "导管", "梗阻", "畸形", "造影", "细胞", "移植", "变性", "肌病", "贫血", "神经核"),
    ),
    "huaxue": (
        "chemistry_terms", 340,
        ("化合物", "酸盐", "络合物", "共聚物", "乳液", "晶体", "酰胺", "乙烯", "乙酸", "脂", "二醇",
         "三醇", "乙酯", "甲酯", "乙胺", "乙醚", "乙醛", "酮", "糖苷", "衍生物", "缓冲液", "催化剂"),
    ),
    "wuzhong": (
        "wildlife_and_wildflowers", 340,
        ("鹦鹉", "绣眼鸟", "潜鸟", "鸫", "鹀", "鸲", "鸬鹚", "比目鱼", "文昌鱼", "鲈", "鲭", "鲱",
         "鳚", "鲉", "魟", "鲨", "鲳", "麂", "羚", "山羊", "蝽", "蛱蝶", "粉蝶", "尺蛾", "三叶草",
         "卫矛", "菝葜", "杓兰", "报春", "秋海棠", "龙胆", "马先蒿", "石斛", "鸢尾"),
    ),
}
BETA48_TOPICS = {
    "diming": (
        "places_and_transport", 340,
        ("立交桥", "铁路桥", "高架桥", "海峡", "国道", "交通枢纽", "换乘站", "公交站", "汽车站",
         "火车站", "港湾", "大道", "工业园", "产业园", "历史街区", "菜市场", "广场", "商场",
         "码头", "隧道", "胡同", "车道", "名胜区", "湿地公园", "体育公园", "纪念园", "景区",
         "行政村", "居民区", "新村", "小区", "家园", "花苑", "新苑", "石桥", "山岭", "水库", "海湾",
         "矿区", "海港", "村委会", "海岸", "河口", "江口", "滩涂", "古镇", "峡谷", "渡口", "铁路"),
    ),
    "yixue": (
        "medical_expression", 150,
        ("囊肿", "成像", "炎症", "镇痛", "显微镜", "上皮", "药物", "检验", "管壁", "肌腱",
         "淋巴结", "衰竭", "色素", "感染", "钙化", "导管", "抗体", "核苷酸", "功能", "胶囊",
         "血管", "肺泡", "神经", "肉芽", "瓣膜", "干细胞", "骨盆", "超声", "培养", "干扰素"),
    ),
    "huaxue": (
        "chemical_names", 330,
        ("羧酸", "氨基酸", "磷酸盐", "硝酸盐", "脂肪酸", "硫酸钠", "碳酸盐", "胺盐", "羟基",
         "氢化物", "聚合物", "溴化物", "碘化物", "盐酸盐", "丙酸", "磺酸盐", "甲醚", "乙醚", "助剂"),
    ),
    "wuzhong": (
        "additional_species", 340,
        ("木兰", "杜鹃", "刺绣球", "斑蝉", "堇菜", "水蕨", "棘鲷", "脂鲤", "裸鲤", "鰕虎鱼",
         "豹蛛", "忍冬", "黄芪", "苔草", "番红花", "大戟", "野豌豆", "槭", "黄杨", "鬣蜥", "鳄蜥",
         "鸡鱼", "银鱼", "角鲨", "背鲨", "猫鲨", "阔叶藻", "观音莲", "虾脊兰", "凤仙花", "六道木",
         "鹦鹉螺", "石鳖", "绣线菊", "天门冬", "金线莲", "虎耳草", "酢浆草", "半边莲", "地锦"),
    ),
}
BETA49_TOPICS = {
    "diming": (
        "landmarks_and_regions", 480,
        ("地铁站", "铁路站", "区政府", "文化中心", "游客中心", "档案馆", "体育中心", "展览馆",
         "少年宫", "文化宫", "美术馆", "艺术馆", "非遗馆", "大学城", "少年儿童图书馆", "儿童公园",
         "国家公园", "森林公园", "国家森林公园", "湖泊", "水系", "盐湖", "峡谷", "峰", "湖",
         "盆地", "平原", "高原", "半岛", "山区", "山口", "沙滩", "岛", "海峡", "江", "运河",
         "河流", "步行街", "鼓楼", "寺院", "古城", "观景台", "高地", "水库", "保护区"),
    ),
    "yixue": (
        "diagnosis_and_treatment", 200,
        ("介入治疗", "康复训练", "手术", "检查", "病理", "筛查", "疗法", "评分",
         "量表", "检测", "受体", "畸形", "分泌", "障碍", "注射", "过敏", "皮疹",
         "综合征", "病变", "失眠", "中毒", "缺血", "压迫", "反射", "综合症", "骨折",
         "疼痛", "增生", "退变", "结节", "血管瘤", "病毒", "结石", "重建", "溃疡"),
    ),
    "wuzhong": (
        "additional_flora_and_fauna", 350,
        ("蜥", "鸦", "椋鸟", "鹨", "燕雀", "蜂鸟", "鹤", "黄鹂", "䴙䴘", "雨燕", "燕鸥",
         "白鹭", "海雀", "土拨鼠", "松鼠", "羚羊", "鼩鼱", "林鸮", "狐猴", "矶鹬", "鞭尾蝎",
         "蝶", "斑螟", "蚕蛾", "蜻蜓", "豆娘", "天牛", "麻蜥", "香鳅", "石斑鱼", "带鱼",
         "鱿鱼", "章鱼", "乌贼", "海螺", "梭子蟹", "珊瑚", "泡桐", "小檗", "绣球", "木槿",
         "锦葵", "马唐", "飞蓬", "佛甲草", "山楂", "花楸", "杜梨", "鼠李", "卫矛", "山茶",
         "珙桐", "香榧", "球兰", "松叶蕨", "虎尾草", "蛇床", "报春", "红景天"),
    ),
}
BETA50_TOPICS = {
    "diming": (
        "local_sites_and_transport", 460,
        ("停车场", "渡船码头", "客运码头", "汽车站", "客运站", "公交总站", "公交场站", "机场",
         "停车区", "服务站", "服务中心", "火车站", "场站", "走廊", "口岸", "驿站", "观景亭",
         "市民中心", "文化站", "活动中心", "体育场", "艺术中心", "书院", "书房", "文化馆",
         "档案馆", "石窟", "古墓", "石刻", "古桥", "古街", "古道", "祠堂", "古迹", "海堤",
         "湿地", "滩地", "滩涂", "浅滩", "草场", "牧场", "溪谷", "沟口", "河滩", "山坳", "隘口",
         "山谷", "山涧", "山溪", "河湾", "洲", "岗", "泾", "湾", "寨", "堰", "崖", "嶂", "岬", "祠"),
    ),
    "yixue": (
        "clinical_and_lab_terms", 160,
        ("积液", "震颤", "判读", "影像", "切除术", "牵引", "损害", "早搏", "纤维化", "免疫法",
         "敏感性", "干预", "收缩压", "舒张压", "血氧", "采血", "血流量", "梗死", "肌无力",
         "血糖", "蛋白尿", "视野", "支气管", "通气", "鼻窦炎", "消毒", "阴性", "阳性"),
    ),
    "huaxue": (
        "laboratory_materials", 250,
        ("水合物", "硅烷", "烷基", "硬脂酸", "软脂酸", "钛酸酯", "酰氯", "氯化铵", "甲酸",
         "磷脂", "氮化物", "碳化物", "硫化物", "氧化剂", "还原剂", "显影液", "吸附剂",
         "荧光剂", "络合剂", "交联剂", "增塑剂", "絮凝剂", "离子交换树脂", "前驱体"),
    ),
    "wuzhong": (
        "additional_birds_and_plants", 460,
        ("山雀", "旋木雀", "岩鹨", "山鹛", "鸦雀", "柳莺", "苇莺", "鹪鹩", "鵐", "蜂鹰", "鹞",
         "鹰雕", "树鹊", "沙鸡", "秧鸡", "竹鸡", "田鸡", "鸊鷉", "水雉", "矮脚鸡", "林鹬", "滨鹬",
         "白眉鸭", "秋沙鸭", "花凫", "树蛙", "雨蛙", "角蟾", "蟹蛛", "蜾蠃", "叶蝉", "沫蝉", "虎甲",
         "石龙子", "守宫", "裸鳃", "藤壶", "瓢虫", "金龟", "螳", "蚱", "薄荷", "地黄", "柴胡",
         "紫菀", "黄精", "山奈", "卷柏", "石松", "花楸", "稠李", "百里香", "落新妇", "景天",
         "金腰", "徐长卿", "红豆杉", "马尾藻", "蕨菜", "紫萁", "栝楼", "八角枫", "桔梗",
         "山龙眼", "银莲花", "银柴", "毛茛", "白头翁", "水青冈", "狗舌草", "千里光", "风信子",
         "蒿", "芥", "穗草", "地不容", "黑三棱", "铁角蕨", "泽泻", "藜"),
    ),
}
BETA51_TOPICS = {
    "diming": (
        "transport_and_local_landmarks", 340,
        ("大桥", "铁路站", "旅游区", "保护区", "航站楼", "水电站", "气象站", "观测站",
         "校区", "旧址", "故居", "陵园", "文创园", "产业园", "园区", "园林", "城墙",
         "市集", "步道", "港区", "半山", "公路", "水道", "隧道", "铁路", "绿道", "码头"),
    ),
    "wuzhong": (
        "additional_local_species", 240,
        ("水母", "海胆", "海星", "鲎", "鳗鲡", "鳟", "鲴", "鸻", "鸢", "鹱", "䴓",
         "鸦", "凤头鹦鹉", "隼", "长臂猿", "狐", "獾", "鼹", "丝鼠", "凤蝶", "灰蝶", "蟋蟀",
         "蝼蛄", "蜣螂", "象甲", "尺蠖", "羊肚菌", "牛肝菌", "地衣", "石耳", "石蕊",
         "拟南芥", "龙葵", "金缕梅", "蜡梅", "女贞", "玉簪", "鸢尾", "铁线莲", "鼠尾草",
         "槲寄生", "糯米椴", "无患子", "楝", "鹅掌楸", "构树", "榉", "白蜡", "鹅耳枥",
         "珊瑚菌", "马勃", "离褶伞", "鹅膏", "平菇", "小檗", "苎麻", "委陵菜", "景天",
         "芒草", "金丝桃", "合欢", "乌头", "紫珠", "接骨木", "五味子", "瓜蒌", "防风",
         "远志", "白芷", "沙参", "瞿麦", "商陆", "蓼", "菊", "苋", "鹅观草", "羊茅"),
    ),
    "yixue": (
        "imaging_and_clinical_terms", 180,
        ("显像", "摄影", "视力", "声束", "甲状腺", "内窥镜", "电子镜", "内镜", "胶片", "镇静",
         "传导", "穿刺", "活检", "固定术", "综合征", "增厚", "测量", "插管", "心房", "血管",
         "脑电图", "心电图", "肌电图", "胰蛋白酶", "缓冲液", "淋巴管", "唾液腺", "髓鞘",
         "核磁共振", "对比剂", "血氧饱和度", "时间窗", "造影剂", "显微图", "聚焦", "图谱"),
    ),
    "huaxue": (
        "polymer_and_imaging_materials", 230,
        ("胶黏剂", "黏合剂", "增稠剂", "防腐剂", "稳定剂", "固化剂", "增韧剂", "上光剂", "涂饰剂",
         "树脂", "合成胶", "橡胶", "预聚体", "聚醚", "感光剂", "光敏剂", "耐火剂", "氧化铝",
         "改性剂", "阻燃剂", "杀菌剂", "起泡剂", "消泡剂", "抗氧剂", "润滑剂", "偶联剂",
         "发色剂", "分散剂", "促进剂", "脱模剂", "着色剂", "反应剂", "表面活性剂", "电解质"),
    ),
}

BETA53_TOPICS = {
    "wuzhong": (
        "taxonomy_and_species", 720,
        ("科", "属", "目", "鹦鹉", "蝙蝠", "兰", "蕨", "苔", "菌", "藻", "蛾"),
    ),
    "huaxue": (
        "chemistry_and_reagents", 500,
        ("有机酸", "多糖", "醇", "环烷", "共聚物", "化合物", "酮", "聚醚", "聚糖", "氢化物",
         "溶胶", "溶液", "缓冲液", "标准液", "催化剂", "试剂", "培养基", "二氧化物", "三氧化物",
         "单体", "萘", "茚", "喹啉", "吡啶", "烷", "烯", "胺", "酯"),
    ),
    "yixue": (
        "anatomy_and_medical_terms", 100,
        ("反射", "腺", "肌", "韧带", "位点", "触点", "血管", "静脉", "动脉", "细胞",
         "综合征", "障碍", "切面", "成像", "造影", "蛋白", "束", "腱", "病变", "卵泡", "抗体",
         "关节", "神经", "神经节", "粘膜", "黏膜"),
    ),
    "yaopin": (
        "drug_formulations", 128,
        ("胶囊", "颗粒", "冲剂", "片剂", "溶液", "气雾剂", "滴眼液", "滴剂", "软膏",
         "凝胶", "贴膏", "糖浆", "混悬液", "分散片", "缓释片", "肠溶片", "缓释胶囊", "栓"),
    ),
}

BETA54_TOPICS = {
    "diming": (
        "public_services_and_transport", 600,
        ("客运中心", "高铁站", "轨道交通站", "公交枢纽", "快速路", "环路", "大道", "宾馆", "招待所",
         "卫生院", "卫生服务中心", "服务大厅", "服务站", "供销社", "粮站", "敬老院", "福利院",
         "活动站", "活动中心", "会议中心", "开发区", "园区", "科技园", "创意园", "创业园",
         "校区", "学院", "少年宫", "展厅", "艺术馆", "艺术中心", "训练馆", "纪念馆",
         "检票口", "检票站", "电站", "水库", "闸", "渡口", "驿站", "隧道", "桥", "码头"),
    ),
    "wuzhong": (
        "additional_wildlife_and_crops", 560,
        ("扁桃", "樟", "椿", "椴", "槐", "槭", "桦", "栎", "栗", "梓", "杜梨", "樱桃", "百里香",
         "香草", "薰衣草", "苋", "葱", "藜", "荠", "蓼", "芥", "山楂", "麦", "稻", "稗",
         "榛", "豆", "藤", "葛", "冬青", "石楠", "铁线莲", "鸢尾", "鸦", "翠鸟", "鸮",
         "鹡鸰", "鹊", "鹀", "䴓", "柳莺", "林莺", "鵐", "斑鸠", "貂", "鼬", "蝾螈",
         "壁虎", "蜥", "蛙", "薮猫", "熊狸", "跳鼠", "沙鼠", "鲂", "鲽", "鳎", "节虾", "长臂虾"),
    ),
    "yixue": (
        "rehabilitation_and_examinations", 160,
        ("随访", "普查", "评估", "成像", "影像", "功能", "测验", "练习", "矫正", "重建",
         "康复", "运动", "锻炼", "力量", "骨密度", "筋膜", "步态", "针刺", "电刺激",
         "机能", "反射", "神经元", "关节囊", "止点", "跟腱", "腱鞘", "肌腱", "骨盐",
         "角膜", "瓣膜", "虹膜", "照射", "呼吸道", "肠道", "耳蜗", "骨骼肌", "乳头肌"),
    ),
}

BETA59_TOPICS = {
    "wuzhong": (
        "additional_waterbirds_and_plants", 128,
        ("鸊鷉", "鹭", "鹳", "鹮", "鹬", "雁", "鹈鹕", "鸥", "鸭", "鸬鹚",
         "眼子菜", "浮萍", "睡莲", "莲", "慈姑", "茨菇", "莎草", "芦苇", "菖蒲", "菱", "萍"),
    ),
}

BETA60_TOPICS = {
    "diming": (
        "public_buildings_and_landmarks", 260,
        ("学院", "研究院", "研究所", "会议中心", "展览馆", "美术馆", "展览中心", "剧院", "医院",
         "图书馆", "纪念馆", "电影院", "体育中心", "体育场", "温泉", "街市", "园区", "口岸", "要塞"),
    ),
    "huaxue": (
        "materials_and_analytical_chemistry", 220,
        ("混合物", "悬浮液", "溶液", "聚合物", "冷却剂", "显色剂", "增塑剂", "清洗剂", "标准品",
         "试剂", "溶剂", "树脂", "蜡", "纤维", "硅胶", "染料", "填料", "指示剂", "电解质", "稳定剂"),
    ),
    "wuzhong": (
        "additional_trees_insects_and_fish", 210,
        ("栎", "枫", "槭", "松", "杉", "柏", "木槿", "枣", "兰", "牡丹", "蝉", "蜂", "蟋蟀",
         "天牛", "蚁", "瓢虫", "叶甲", "萤", "青鳉", "鳑鲏", "石斑鱼", "鲤", "鲫", "鲈"),
    ),
}

BETA61_TOPICS = {
    "diming": (
        "city_services_and_neighborhoods", 280,
        ("办事处", "派出所", "居委会", "市政厅", "政务中心", "行政中心", "管理中心", "社区中心",
         "服务中心", "卫生中心", "疾控中心", "体育馆", "游泳馆", "客运站", "换乘站", "公交站",
         "城际站", "地铁站", "铁路站", "货运站", "物流园", "工业园", "村委会", "社区", "小区"),
    ),
    "yixue": (
        "clinical_tests_and_rehabilitation", 230,
        ("造影", "成像", "检测", "检查", "评估", "评分", "内镜", "反射", "活检", "康复",
         "训练", "手术", "测定", "监测", "试验", "离心", "置换", "转位", "血清", "抗体",
         "综合征", "症候群", "血栓", "损伤", "畸形", "扭伤", "腱鞘", "腕骨", "筋膜"),
    ),
}

BETA62_TOPICS = {
    "huaxue": (
        "analytical_and_materials_terms", 260,
        ("溶液", "高分子", "胶体", "颗粒", "薄膜", "试纸", "钝化剂", "稳定剂", "电解质", "吸附剂",
         "干燥剂", "复合物", "络合物", "树脂", "聚合物", "酐", "酸盐", "磺酸", "氧化物", "硅酸盐"),
    ),
}

BETA63_TOPICS = {
    "diming": (
        "cultural_sites_and_public_spaces", 170,
        ("文化馆", "展览厅", "少年宫", "文化宫", "艺术中心", "文体中心", "古迹", "遗址", "广场",
         "观景台", "步道", "码头", "灯塔", "文化街", "古镇", "古村", "书院", "会馆", "纪念碑"),
    ),
    "wuzhong": (
        "wetland_and_marine_species", 140,
        ("蛤", "蚌", "鲆", "鳐", "魟", "鲨", "鲼", "海星", "海兔", "海胆", "磷虾", "水母", "石珊瑚",
         "旗鱼", "沙丁鱼", "水蚤", "田螺", "湿地苔", "兰", "石竹", "报春", "杜鹃"),
    ),
}

EXACT_BATCH_TOPICS = {
    "beta47": BETA47_TOPICS, "beta48": BETA48_TOPICS, "beta49": BETA49_TOPICS, "beta50": BETA50_TOPICS,
    "beta51": BETA51_TOPICS, "beta52": {}, "beta53": BETA53_TOPICS, "beta54": BETA54_TOPICS,
    "beta59": BETA59_TOPICS, "beta60": BETA60_TOPICS, "beta61": BETA61_TOPICS, "beta62": BETA62_TOPICS,
    "beta63": BETA63_TOPICS,
}
TOWNSHIP_SOURCE = {
    "source": (
        "https://raw.githubusercontent.com/modood/Administrative-divisions-of-China/"
        "c49d495b40ac73eb1a66f6eeae5f8fd10696f035/dist/streets.csv"
    ),
    "sha256": "831dc1c483079cee166717118e57f4b69ef6212c699dbd4bff868b59513ac14b",
    "license": "WTFPL-2.0",
    "as_of": "2023-06-30",
}
TOWNSHIP_NAME = re.compile(r"[\u4e00-\u9fff]{2,6}(?:街道|镇|乡)")
# Revisit this previously screened homophone before selecting from the broader place-name list.
BATCH_PRIORITY = {"beta47": {"钟山公园"}}


def stock_dictionary(archive, *, correct_ice=False):
    stock = set()
    readings = defaultdict(set)
    for name in archive.namelist():
        if not name.startswith(RIME) or not name.endswith(".dict.yaml"):
            continue
        with TextIOWrapper(archive.open(name), encoding="utf-8-sig") as stream:
            lines = stream
            if correct_ice and name == RIME + ICE_EXT:
                lines = StringIO(remove_incorrect_ice_readings(stream.read()))
            for row in dictionary_rows(lines):
                stock.add(word_key(row[0]))
                if name == RIME + "cn_dicts/8105.dict.yaml" and len(row) > 1:
                    text, code = row[:2]
                    if len(text) == 1 and re.fullmatch("[a-z]+", code):
                        readings[text].add(code)
    for name in archive.namelist():
        if name.startswith(RIME + NAME + "_") and name.endswith(".txt"):
            for row in archive.read(name).decode("utf-8").splitlines():
                if row and not row.startswith("#"):
                    stock.add(word_key(row.split("\t")[0]))
    return stock, readings


def words(paths, rules, stock, readings):
    validator = reading_validator(readings)
    readings_by_word = defaultdict(set)
    by_category = {}
    for label, path in paths.items():
        category, cap, eligible = rules[label]

        def include(word):
            return (3 <= len(word) <= 8 and word_key(word) not in stock and
                    all(char in readings for char in word) and eligible(word))

        rows = {}
        for word, reading, weight in wanxiang_rows(path, include, validator):
            if weight:
                readings_by_word[word].add(reading)
                rows[word, reading] = max(weight, rows.get((word, reading), 0))
        by_category[category] = cap, rows
    return by_category, readings_by_word


def existing_catalog(archive):
    notice = archive.read("assets/licenses/suishen-dictionary/exact-words.json")
    manifest = json.loads(notice)
    tables = {}
    for scheme in ("full", "flypy"):
        name = f"{NAME}_{scheme}.txt"
        contents = archive.read(RIME + name)
        spec = manifest["tables"][scheme]
        if spec != {"file": name, "sha256": sha256(contents).hexdigest()}:
            raise ValueError(f"Existing exact lookup table failed verification: {name}")
        rows = [line.split("\t") for line in contents.decode("utf-8").splitlines()
                if line and not line.startswith("#")]
        tables[scheme] = {word: code for word, code, weight in rows}
        if (not all(weight == "1" for _, _, weight in rows)
                or len(rows) != len(tables[scheme]) or len({code for _, code, _ in rows}) != len(rows)):
            raise ValueError(f"Invalid existing exact lookup rows: {name}")
    total = manifest["net_new_forms"]
    if (tables["full"].keys() != tables["flypy"].keys() or len(tables["full"]) != total
            or sum(manifest["counts"].values()) != total):
        raise ValueError("Existing exact lookup table totals do not agree")
    return tables, manifest, sha256(notice).hexdigest()


def editorial_rows(path, stock, readings):
    validate = reading_validator(readings)
    entries = {}
    seen = set()
    for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if not line or line.startswith("#"):
            continue
        word, code = line.split("\t")
        key = word_key(word)
        if (not 2 <= len(word) <= 8 or not all(char in readings for char in word)
                or validate(word, code) != code or key in seen):
            raise ValueError(f"Invalid editorial entry in {path}:{number}: {word}")
        seen.add(key)
        if key not in stock:
            entries[word, code] = 1
    return entries


def township_rows(path, stock, readings):
    verify(path, TOWNSHIP_SOURCE["sha256"])
    provinces = defaultdict(list)
    seen = set()
    with path.open(encoding="utf-8-sig", newline="") as stream:
        reader = DictReader(stream)
        if reader.fieldnames != ["code", "name", "areaCode", "provinceCode", "cityCode"]:
            raise ValueError("Unexpected township snapshot columns")
        for row in reader:
            name = row["name"]
            key = word_key(name)
            if key in seen:
                continue
            seen.add(key)
            if (key not in stock and TOWNSHIP_NAME.fullmatch(name)
                    and all(len(readings.get(char, ())) == 1 for char in name)):
                reading = " ".join(next(iter(readings[char])) for char in name)
                provinces[row["provinceCode"]].append((name, reading))

    # Interleave provinces before resolving same-code names.
    ordered = (entry for group in zip_longest(*(provinces[key] for key in sorted(provinces)))
               for entry in group if entry is not None)
    return {entry: -index for index, entry in enumerate(ordered)}


def generate(args):
    initial = {"full": {}, "flypy": {}}
    published_prefixes = {scheme: {} for scheme in initial}
    prior_manifest = {}
    prior_manifest_sha256 = None
    editorial_only = args.extend_existing and args.editorial and not any(
        (args.batch, args.topics, args.reviewed, args.wanxiang_base)
    )
    if args.batch and not args.extend_existing:
        raise ValueError("--batch requires --extend-existing")
    if (args.batch == "beta52") != bool(args.townships):
        raise ValueError("--townships is required for beta52 and reserved for that batch")
    if bool(args.reviewed) != bool(args.wanxiang_base):
        raise ValueError("--reviewed and --wanxiang-base must be supplied together")
    topic_only_batches = ("beta52", "beta53", "beta54", "beta59", "beta60", "beta61", "beta62", "beta63")
    if not editorial_only and args.batch not in topic_only_batches and not args.reviewed:
        raise ValueError("--reviewed and --wanxiang-base are required for this batch")
    correct_ice = args.batch == "beta62"
    with ZipFile(args.prior_apk) as archive:
        stock, readings = stock_dictionary(archive, correct_ice=correct_ice)
        double = xiaohe_algebra(archive.read(RIME + "double_pinyin_flypy.schema.yaml").decode("utf-8"))
        if args.extend_existing:
            initial, prior_manifest, prior_manifest_sha256 = existing_catalog(archive)
            for scheme, complete_codes in initial.items():
                path = RIME + f"suishen_exact_prefix_{scheme}.txt"
                if path in archive.namelist():
                    rows = [line.split("\t") for line in archive.read(path).decode("utf-8").splitlines()
                            if line and not line.startswith("#")]
                    aliases = {prefix: word for word, prefix, _ in rows}
                    expected = exact_prefix_completions(complete_codes)
                    expected.update(prior_manifest.get("preserved_prefixes", {}).get(scheme, {}))
                    if len(aliases) != len(rows) or aliases != expected or any(row[-1] != "1" for row in rows):
                        raise ValueError(f"Existing prefix table failed verification: {path}")
                    published_prefixes[scheme] = aliases

    paths, specs, rules = {}, {}, {}
    if args.reviewed:
        reviewed = {
            word for line in args.reviewed.read_text(encoding="utf-8").splitlines()
            if not line.startswith("#") for word in line.split()
        }
        paths["jichu"] = args.wanxiang_base
        specs["jichu"] = BASE_REVISION, BASE_SHA256
        rules["jichu"] = "reviewed", len(reviewed), reviewed.__contains__
    exclusions = {}
    if args.exclusions:
        exclusions = json.loads(args.exclusions.read_text(encoding="utf-8"))
        if not isinstance(exclusions, dict) or not all(isinstance(reason, str) and reason for reason in exclusions.values()):
            raise ValueError("Exclusions must map words to reasons")
    if editorial_only:
        topics = {}
    else:
        topics = EXACT_BATCH_TOPICS.get(args.batch, EXTENSION_TOPICS if args.extend_existing else TOPICS)
    if topics and args.topics is None:
        raise ValueError("--topics is required for this batch")
    for label, (category, cap, suffixes) in topics.items():
        paths[label] = args.topics / f"{label}.dict.yaml"
        specs[label] = WANXIANG, WANXIANG_TABLES[label][2]
        three_character_batches = (
            "beta48", "beta49", "beta50", "beta51", "beta53", "beta54", "beta59", "beta60", "beta61", "beta62", "beta63",
        )
        minimum = 3 if args.batch in three_character_batches else 4
        rules[label] = category, cap, lambda word, endings=suffixes: len(word) >= minimum and word.endswith(endings)
    for label, path in paths.items():
        verify(path, specs[label][1])

    by_category, unique = words(paths, rules, stock, readings)
    if args.editorial:
        manual = editorial_rows(args.editorial, stock, readings)
        for word, reading in manual:
            unique[word].add(reading)
        by_category = {"editorial_phrases": (len(manual), manual), **by_category}
    if args.townships:
        places = township_rows(args.townships, stock, readings)
        for word, reading in places:
            unique[word].add(reading)
        by_category["townships_and_subdistricts"] = len(places), places
    counts = Counter()
    picked = {}
    occupied = {scheme: set(rows.values()) | published_prefixes[scheme].keys() for scheme, rows in initial.items()}
    priority = BATCH_PRIORITY.get(args.batch, ())
    for category, (cap, candidates) in by_category.items():
        in_order = sorted(candidates, key=lambda row: (row[0] not in priority, -candidates[row], *row))
        for word, reading in in_order:
            if counts[category] == cap:
                break
            if word_key(word) in picked or len(unique[word]) != 1:
                continue
            parts = reading.split()
            syllables = [double(part) for part in parts]
            if any(part is None for part in syllables):
                continue
            codes = {"full": "".join(parts), "flypy": "".join(syllables)}
            minimum = 4 if category == "editorial_phrases" and len(word) == 2 else 6
            if any(len(code) < minimum or code in occupied[scheme] for scheme, code in codes.items()):
                continue
            for scheme, code in codes.items():
                occupied[scheme].add(code)
            picked[word_key(word)] = word, reading, category, codes
            counts[category] += 1
    selected = {row[0] for row in picked.values()}
    if exclusions.keys() - selected:
        raise ValueError("An exclusion did not match a selected word")
    for word in exclusions:
        _, _, category, _ = picked.pop(word_key(word))
        counts[category] -= 1
    corrections = {}
    if correct_ice:
        for (word, obsolete, _), reading in ICE_READING_CORRECTIONS.items():
            entry = picked.get(word_key(word))
            if entry is None or (word, reading) != entry[:2]:
                raise ValueError(f"Corrected reading has no exact lookup entry: {word} {reading}")
            corrections[word] = {"removed": obsolete, "added": reading}
    if not picked:
        raise ValueError("Exact lookup table is empty")

    args.output.mkdir(parents=True, exist_ok=True)
    source = dict(prior_manifest.get("source", {}))
    for label, (revision, checksum) in specs.items():
        source[label] = {
            "source": f"https://github.com/amzxyz/rime-wanxiang-data/blob/{revision}/dicts/{label}.dict.yaml",
            "sha256": checksum,
            "license": "CC BY 4.0",
        }
    if args.townships:
        source["townships"] = TOWNSHIP_SOURCE
    tables = {}
    preserved = {}
    for scheme in occupied:
        filename = f"{NAME}_{scheme}.txt"
        header = [
            "# Rime table",
            "# coding: utf-8",
            "# Wanxiang Pinyin contributors. Adapted under CC BY 4.0.",
        ]
        if "townships" in source:
            header.append("# Township names from modood and contributors, WTFPL-2.0.")
        entries = [(code, word) for word, code in initial[scheme].items()]
        entries.extend((codes[scheme], word) for word, _, _, codes in picked.values())
        table = sorted(entries)
        rows = [f"{word}\t{code}\t1" for code, word in table]
        save(args.output / filename, "\n".join(header + rows) + "\n")
        tables[scheme] = {"file": filename, "sha256": digest(args.output / filename)}
        current_aliases = exact_prefix_completions({word: code for code, word in table})
        exceptions = {prefix: word for prefix, word in sorted(published_prefixes[scheme].items())
                      if prefix not in current_aliases}
        if exceptions:
            preserved[scheme] = exceptions
    inventory = [{"word": word, "reading": reading, "category": category}
                 for word, reading, category, _ in sorted(picked.values())]
    manifest = {
        "source": source,
        "baseline_apk_sha256": digest(args.prior_apk),
    }
    if args.reviewed:
        manifest["reviewed_words_sha256"] = digest(args.reviewed)
    manifest.update({
        "counts": Counter(prior_manifest.get("counts", {})) + counts,
        "net_new_forms": len(initial["full"]) + len(picked),
        "tables": tables,
        "exclusions": exclusions,
    })
    if args.editorial:
        manifest["editorial_words_sha256"] = digest(args.editorial)
    if preserved:
        manifest["preserved_prefixes"] = preserved
    if prior_manifest_sha256:
        manifest["extension"] = {
            "prior_manifest_sha256": prior_manifest_sha256, "counts": counts, "net_new_forms": len(picked),
        }
        if args.batch:
            manifest["extension"]["batch"] = args.batch
        if corrections:
            manifest["extension"]["corrected_stock_forms"] = corrections
            manifest["extension"]["added_word_forms"] = len(picked) - len(corrections)
    save(args.output / "exact-words.json", json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
    return inventory


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--prior-apk", type=Path, required=True)
    parser.add_argument("--wanxiang-base", type=Path)
    parser.add_argument("--topics", type=Path)
    parser.add_argument("--reviewed", type=Path)
    parser.add_argument("--editorial", type=Path, help="Reviewed word and Pinyin pairs checked against Rime Ice readings")
    parser.add_argument("--townships", type=Path, help="Pinned streets.csv snapshot for the beta52 expansion")
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--exclusions", type=Path)
    parser.add_argument("--inventory", type=Path)
    parser.add_argument("--batch", choices=EXACT_BATCH_TOPICS, help="Use the selected expansion's topic rules")
    parser.add_argument("--extend-existing", action="store_true",
                        help="Keep the verified APK catalog and fill only unused full Pinyin and Xiaohe codes")
    args = parser.parse_args()
    inventory = generate(args)
    if args.inventory:
        save(args.inventory, json.dumps(inventory, ensure_ascii=False, indent=2) + "\n")
    print(f"{len(inventory)} new word forms")


if __name__ == "__main__":
    main()
