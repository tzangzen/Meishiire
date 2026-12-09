// P53a 合成名片生成器纯逻辑模块（不依赖 canvas，可在 Node require 或 vm 沙盒运行）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53.js tools/eval/output/s53
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53.js tools/eval/output/s53

const S53_SEEDS = {
  tune: 5301,
  val: 5302,
  holdout: 5303,
  shuffle: 5304
};

const S53_LANGS = ["ja", "en", "zh-CN", "zh-TW"];
const S53_SETS = ["tune", "val", "holdout"];
const S53_SET_QUOTAS = { tune: 80, val: 35, holdout: 35 }; // 每语言 150，合计 600

const S53_SEEN_TEMPLATES_COMMON = [
  "S53_T1_LEFT_BAR",
  "S53_T2_TOP_BAND",
  "S53_T3_CENTER_CLEAN",
  "S53_T4_RIGHT_ACCENT",
  "S53_T5_SPLIT_PANEL",
  "S53_T6_HERO_HEADER"
];
const S53_UNSEEN_TEMPLATE = "S53_T7_UNSEEN_CORNER";
const S53_JA_VERTICAL_TEMPLATE = "S53_T8_JA_VERTICAL";
const S53_ALL_TEMPLATES = [
  ...S53_SEEN_TEMPLATES_COMMON,
  S53_UNSEEN_TEMPLATE,
  S53_JA_VERTICAL_TEMPLATE
];

const S53_ALL_FEATURES = [
  "bilingual",
  "dept_title_one_line",
  "title_only",
  "title_before_dept",
  "multi_title",
  "name_middle_initial",
  "name_all_caps",
  "zh_with_en_name",
  "company_no_suffix",
  "company_hero",
  "multi_phone",
  "addr_two_lines",
  "with_url"
];

const S53_APPLICABLE_FEATURES = {
  ja: [
    "bilingual",
    "dept_title_one_line",
    "title_only",
    "title_before_dept",
    "multi_title",
    "company_no_suffix",
    "company_hero",
    "multi_phone",
    "addr_two_lines",
    "with_url"
  ],
  en: [
    "dept_title_one_line",
    "title_only",
    "title_before_dept",
    "multi_title",
    "name_middle_initial",
    "name_all_caps",
    "company_no_suffix",
    "company_hero",
    "multi_phone",
    "addr_two_lines",
    "with_url"
  ],
  "zh-CN": [
    "bilingual",
    "dept_title_one_line",
    "title_only",
    "title_before_dept",
    "multi_title",
    "zh_with_en_name",
    "company_no_suffix",
    "company_hero",
    "multi_phone",
    "addr_two_lines",
    "with_url"
  ],
  "zh-TW": [
    "bilingual",
    "dept_title_one_line",
    "title_only",
    "title_before_dept",
    "multi_title",
    "zh_with_en_name",
    "company_no_suffix",
    "company_hero",
    "multi_phone",
    "addr_two_lines",
    "with_url"
  ]
};

const S53_ALLOWED_PHONE_PREFIXES = {
  ja: ["03-", "06-", "052-", "092-", "045-", "011-", "090-", "080-", "070-", "+81 "],
  "zh-CN": ["010-", "021-", "0755-", "0571-", "028-", "020-", "025-", "+86 "],
  "zh-TW": ["+886 2 ", "+886 3 ", "+886 4 ", "+886 7 ", "+886 9", "+852 "],
  en: ["+1 ", "+44 ", "+65 "]
};

function createRng(seed) {
  let s = seed >>> 0;
  return function rng() {
    let t = (s += 0x6d2b79f5);
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function pickFrom(rng, arr) {
  return arr[Math.floor(rng() * arr.length)];
}

function shuffleWithRng(rng, arr) {
  const copy = arr.slice();
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1));
    const tmp = copy[i];
    copy[i] = copy[j];
    copy[j] = tmp;
  }
  return copy;
}

const S53_PALETTES = [
  { bg: "#ffffff", primary: "#172536", secondary: "#475569", accent: "#1d4ed8", brandBg: "#f1f5f9", brandText: "#0f172a" },
  { bg: "#fcfcfb", primary: "#1f2937", secondary: "#4b5563", accent: "#0f766e", brandBg: "#e2e8f0", brandText: "#111827" },
  { bg: "#ffffff", primary: "#0f172a", secondary: "#334155", accent: "#b45309", brandBg: "#1e293b", brandText: "#f8fafc" },
  { bg: "#f8fafc", primary: "#0c4a6e", secondary: "#334155", accent: "#0284c7", brandBg: "#e0f2fe", brandText: "#0c4a6e" },
  { bg: "#ffffff", primary: "#1e1b4b", secondary: "#3730a3", accent: "#4338ca", brandBg: "#312e81", brandText: "#ffffff" },
  { bg: "#faf9f6", primary: "#27272a", secondary: "#52525b", accent: "#be123c", brandBg: "#f4f4f5", brandText: "#18181b" }
];

// 全新词库：按约 80% shared / 20% unseen 切分；unseen 段仅允许出现在 val 与 holdout
const S53_VOCAB = {
  ja: {
    lastNames: {
      shared: [
        { t: "中島", r: "nakajima" }, { t: "西村", r: "nishimura" }, { t: "原田", r: "harada" },
        { t: "長田", r: "nagata" }, { t: "松田", r: "matsuda" }, { t: "宮崎", r: "miyazaki" },
        { t: "内田", r: "uchida" }, { t: "竹内", r: "takeuchi" }, { t: "野口", r: "noguchi" },
        { t: "杉山", r: "sugiyama" }, { t: "千葉", r: "chiba" }, { t: "大塚", r: "otsuka" },
        { t: "増田", r: "masuda" }, { t: "平野", r: "hirano" }, { t: "武田", r: "takeda" },
        { t: "横山", r: "yokoyama" }, { t: "谷口", r: "taniguchi" }, { t: "水野", r: "mizuno" },
        { t: "菊地", r: "kikuchi" }, { t: "今井", r: "imai" }, { t: "河野", r: "kono" },
        { t: "藤井", r: "fujii" }, { t: "太田", r: "ota" }, { t: "柴田", r: "shibata" }
      ],
      unseen: [
        { t: "黒田", r: "kuroda" }, { t: "沢田", r: "sawada" }, { t: "吉川", r: "yoshikawa" },
        { t: "浜田", r: "hamada" }, { t: "矢野", r: "yano" }, { t: "大野", r: "ono" }
      ]
    },
    firstNames: {
      shared: [
        { t: "晃", r: "akira" }, { t: "徹", r: "toru" }, { t: "勇気", r: "yuki" },
        { t: "和也", r: "kazuya" }, { t: "浩司", r: "koji" }, { t: "慎吾", r: "shingo" },
        { t: "剛", r: "tsuyoshi" }, { t: "篤", r: "atsushi" }, { t: "哲也", r: "tetsuya" },
        { t: "秀樹", r: "hideki" }, { t: "恵子", r: "keiko" }, { t: "由美", r: "yumi" },
        { t: "真紀", r: "maki" }, { t: "沙織", r: "saori" }, { t: "愛", r: "ai" },
        { t: "千恵", r: "chie" }, { t: "理恵", r: "rie" }, { t: "美香", r: "mika" },
        { t: "香織", r: "kaori" }, { t: "朋子", r: "tomoko" }, { t: "謙太", r: "kenta" },
        { t: "竜也", r: "tatsuya" }, { t: "俊介", r: "shunsuke" }, { t: "大樹", r: "daiki" }
      ],
      unseen: [
        { t: "優太", r: "yuta" }, { t: "達也", r: "tatsuya" }, { t: "真理", r: "mari" },
        { t: "慶子", r: "keiko" }, { t: "颯太", r: "sota" }, { t: "彩香", r: "ayaka" }
      ]
    },
    companies: {
      shared: [
        { base: "太陽精密機械", suffix: "株式会社", prefixSuffix: false, en: "Taiyo Precision Machinery Corp.", domain: "taiyo-pm.co.jp" },
        { base: "明光システム", suffix: "株式会社", prefixSuffix: true, en: "Meiko Systems Inc.", domain: "meiko-sys.co.jp" },
        { base: "北辰テクノロジーズ", suffix: "株式会社", prefixSuffix: false, en: "Hokushin Technologies Ltd.", domain: "hokushin-tech.co.jp" },
        { base: "桜井商産", suffix: "株式会社", prefixSuffix: false, en: "Sakurai Trading Co., Ltd.", domain: "sakurai-trd.co.jp" },
        { base: "京浜エネルギー", suffix: "株式会社", prefixSuffix: true, en: "Keihin Energy Corp.", domain: "keihin-energy.co.jp" },
        { base: "新星マシナリー", suffix: "株式会社", prefixSuffix: false, en: "Shinsei Machinery Inc.", domain: "shinsei-mach.co.jp" },
        { base: "瑞穂ソフトウェア", suffix: "株式会社", prefixSuffix: true, en: "Mizuho Software Inc.", domain: "mizuho-sw.co.jp" },
        { base: "東亜ケミカル", suffix: "株式会社", prefixSuffix: false, en: "Toa Chemical Co., Ltd.", domain: "toa-chem.co.jp" },
        { base: "白川建設工業", suffix: "株式会社", prefixSuffix: false, en: "Shirakawa Construction Corp.", domain: "shirakawa-const.co.jp" },
        { base: "青葉ネットワーク", suffix: "合同会社", prefixSuffix: true, en: "Aoba Network LLC", domain: "aoba-net.co.jp" },
        { base: "鳳凰医療機器", suffix: "株式会社", prefixSuffix: false, en: "Houou Medical Devices Inc.", domain: "houou-med.co.jp" },
        { base: "関西ロボティクス", suffix: "株式会社", prefixSuffix: false, en: "Kansai Robotics Inc.", domain: "kansai-robo.co.jp" },
        { base: "緑風バイオラボ", suffix: "株式会社", prefixSuffix: true, en: "Ryokufu BioLab Corp.", domain: "ryokufu-bio.co.jp" },
        { base: "大和川運輸", suffix: "株式会社", prefixSuffix: false, en: "Yamatogawa Transport Co., Ltd.", domain: "yamatogawa-tr.co.jp" },
        { base: "富士見設計事務所", suffix: "株式会社", prefixSuffix: true, en: "Fujimi Design Studio Inc.", domain: "fujimi-ds.co.jp" },
        { base: "南海光学工業", suffix: "株式会社", prefixSuffix: false, en: "Nankai Optics Co., Ltd.", domain: "nankai-opt.co.jp" }
      ],
      unseen: [
        { base: "蒼穹データラボ", suffix: "株式会社", prefixSuffix: true, en: "Sokyu Data Lab Inc.", domain: "sokyu-lab.co.jp" },
        { base: "銀河エレクトロニクス", suffix: "株式会社", prefixSuffix: false, en: "Ginga Electronics Corp.", domain: "ginga-elec.co.jp" },
        { base: "武蔵野環境開発", suffix: "株式会社", prefixSuffix: false, en: "Musashino Eco Dev Inc.", domain: "musashino-eco.co.jp" },
        { base: "常盤フィナンシャル", suffix: "株式会社", prefixSuffix: true, en: "Tokiwa Financial Group", domain: "tokiwa-fin.co.jp" }
      ]
    },
    deptModifiers: {
      shared: ["クラウド", "法人営業", "基盤技術", "商品企画", "国内事業", "製品開発", "情報システム", "顧客支援"],
      unseen: ["次世代AI", "海外提携"]
    },
    deptHeads: {
      shared: ["部", "室", "課", "センター"],
      unseen: ["グループ"]
    },
    titleModifiers: {
      shared: ["", "事業", "営業", "開発", "統括"],
      unseen: ["戦略", "推進"]
    },
    titleHeads: {
      shared: ["部長", "課長", "主任", "マネジャー", "室長"],
      unseen: ["リーダー", "ディレクター"]
    },
    bilingualTitles: {
      shared: ["Senior Manager", "Division Director", "Lead Engineer", "General Manager", "Section Chief", "Principal Consultant"],
      unseen: ["Executive Advisor", "Strategy Lead"]
    },
    slogans: {
      shared: ["技術でつなぐ、次の社会へ。", "確かな品質と誠実な対応。", "Engineering Tomorrow Together."],
      unseen: ["社会インフラの未来を設計する。"]
    },
    addresses: {
      shared: [
        { line1: "〒103-0027 東京都中央区日本橋2-5-1", line2: "日本橋高島屋三井ビル14F", telPre: "03-", mobPre: "090-" },
        { line1: "〒150-0002 東京都渋谷区渋谷2-24-12", line2: "渋谷スクランブルスクエア30F", telPre: "03-", mobPre: "080-" },
        { line1: "〒541-0041 大阪府大阪市中央区北浜4-7-28", line2: "住友ビル2号館9F", telPre: "06-", mobPre: "090-" },
        { line1: "〒220-0012 神奈川県横浜市西区みなとみらい3-6-1", line2: "みなとみらいセンタービル11F", telPre: "045-", mobPre: "070-" },
        { line1: "〒060-0005 北海道札幌市中央区北5条西2-5", line2: "JRタワーオフィスプラザさっぽろ16F", telPre: "011-", mobPre: "080-" }
      ],
      unseen: [
        { line1: "〒460-0008 愛知県名古屋市中区栄3-18-1", line2: "ナディアパークビジネスセンタービル12F", telPre: "052-", mobPre: "090-" },
        { line1: "〒810-0001 福岡県福岡市中央区天神1-11-1", line2: "ワン・フクオカ・ビルディング15F", telPre: "092-", mobPre: "080-" }
      ]
    }
  },
  en: {
    lastNames: {
      shared: [
        "Anderson", "Bennett", "Campbell", "Davidson", "Fletcher", "Foster",
        "Graham", "Henderson", "Jenkins", "Kennedy", "Lawrence", "Mitchell",
        "Nelson", "Palmer", "Reynolds", "Sanders", "Stewart", "Sullivan",
        "Wallace", "Watson", "Brooks", "Carter", "Coleman", "Powell"
      ],
      unseen: ["Barker", "Chapman", "Dawson", "Ferguson", "Morrison", "Spencer"]
    },
    firstNames: {
      shared: [
        "Ethan", "Liam", "Mason", "Logan", "Owen", "Caleb",
        "Nathan", "Ryan", "Dylan", "Samuel", "Hannah", "Grace",
        "Chloe", "Zoe", "Nora", "Clara", "Alice", "Rachel",
        "Laura", "Sarah", "David", "Andrew", "Thomas", "Peter"
      ],
      unseen: ["Gavin", "Trevor", "Audrey", "Miriam", "Victor", "Natalie"]
    },
    middleInitials: ["A.", "B.", "C.", "D.", "E.", "J.", "K.", "L.", "M.", "R.", "S.", "T.", "W."],
    companies: {
      shared: [
        { base: "Northstar Analytics", suffix: "Inc.", domain: "northstar-analytics.com" },
        { base: "Harborview Capital", suffix: "LLC", domain: "harborviewcap.com" },
        { base: "Redwood Systems", suffix: "Corp.", domain: "redwoodsys.com" },
        { base: "Cascade Engineering", suffix: "Ltd.", domain: "cascade-eng.co.uk" },
        { base: "Meridian BioTech", suffix: "Inc.", domain: "meridianbio.com" },
        { base: "Ironclad Security", suffix: "LLC", domain: "ironcladsec.com" },
        { base: "Clearwater Logistics", suffix: "Group", domain: "clearwaterlog.com" },
        { base: "Evergreen Telecom", suffix: "Corp.", domain: "evergreentel.com" },
        { base: "Keystone Architecture", suffix: "Partners", domain: "keystonearch.com" },
        { base: "Pacific Rim Ventures", suffix: "Ltd.", domain: "pacificrim-v.sg" },
        { base: "Oakridge Manufacturing", suffix: "Inc.", domain: "oakridgemfg.com" },
        { base: "Bridgewater Consulting", suffix: "LLC", domain: "bridgewatercon.com" },
        { base: "Solstice Energy", suffix: "Corp.", domain: "solstice-energy.com" },
        { base: "Valiant Robotics", suffix: "Inc.", domain: "valiantrobo.com" },
        { base: "Granite Financial", suffix: "Group", domain: "granitefin.co.uk" },
        { base: "Vector Cloud", suffix: "Ltd.", domain: "vectorcloud.io" }
      ],
      unseen: [
        { base: "Cobalt Photonics", suffix: "Inc.", domain: "cobaltphotonics.com" },
        { base: "Westbrook Maritime", suffix: "Ltd.", domain: "westbrookmaritime.co.uk" },
        { base: "Aurora Materials", suffix: "Corp.", domain: "auroramat.com" },
        { base: "Kestrel Advisory", suffix: "LLC", domain: "kestreladvisory.sg" }
      ]
    },
    deptModifiers: {
      shared: ["Digital", "Commercial", "Product", "Supply Chain", "Financial", "Engineering", "Customer", "Corporate"],
      unseen: ["Quantum", "Sustainability"]
    },
    deptHeads: {
      shared: ["Operations", "Strategy", "Development", "Division"],
      unseen: ["Analytics"]
    },
    titleModifiers: {
      shared: ["", "Senior", "Associate", "Regional", "Executive", "Assistant"],
      unseen: ["Deputy", "Global"]
    },
    titleHeads: {
      shared: ["Director", "Manager", "Engineer", "Officer", "Consultant"],
      unseen: ["Specialist", "Advisor"]
    },
    slogans: {
      shared: ["Precision at global scale.", "Building resilient infrastructure.", "Trusted by enterprise leaders."],
      unseen: ["Shaping sustainable industry standards."]
    },
    addresses: {
      shared: [
        { line1: "233 South Wacker Drive, Suite 4200", line2: "Chicago, IL 60606, USA", telPre: "+1 312 555 ", mobPre: "+1 312 409 " },
        { line1: "400 Congress Avenue, Floor 12", line2: "Austin, TX 78701, USA", telPre: "+1 512 555 ", mobPre: "+1 512 630 " },
        { line1: "30 St Mary Axe, Level 19", line2: "London EC3A 8BF, United Kingdom", telPre: "+44 20 7123 ", mobPre: "+44 7700 90" },
        { line1: "8 Marina View, #14-05 Asia Square Tower 1", line2: "Singapore 018960", telPre: "+65 6221 ", mobPre: "+65 9128 " },
        { line1: "1201 Third Avenue, Suite 1500", line2: "Seattle, WA 98101, USA", telPre: "+1 206 555 ", mobPre: "+1 206 742 " }
      ],
      unseen: [
        { line1: "One International Place, 21st Floor", line2: "Boston, MA 02110, USA", telPre: "+1 617 555 ", mobPre: "+1 617 820 " },
        { line1: "2000 McGill College Ave, Suite 900", line2: "Montreal, QC H3A 3H3, Canada", telPre: "+1 514 555 ", mobPre: "+1 514 703 " }
      ]
    }
  },
  "zh-CN": {
    lastNames: {
      shared: [
        { t: "方", r: "fang" }, { t: "石", r: "shi" }, { t: "姚", r: "yao" }, { t: "谭", r: "tan" },
        { t: "廖", r: "liao" }, { t: "邹", r: "zou" }, { t: "熊", r: "xiong" }, { t: "金", r: "jin" },
        { t: "陆", r: "lu" }, { t: "郝", r: "hao" }, { t: "孔", r: "kong" }, { t: "白", r: "bai" },
        { t: "崔", r: "cui" }, { t: "康", r: "kang" }, { t: "毛", r: "mao" }, { t: "邱", r: "qiu" },
        { t: "秦", r: "qin" }, { t: "江", r: "jiang" }, { t: "史", r: "shi" }, { t: "顾", r: "gu" },
        { t: "侯", r: "hou" }, { t: "邵", r: "shao" }, { t: "孟", r: "meng" }, { t: "龙", r: "long" }
      ],
      unseen: [
        { t: "万", r: "wan" }, { t: "段", r: "duan" }, { t: "雷", r: "lei" },
        { t: "钱", r: "qian" }, { t: "汤", r: "tang" }, { t: "尹", r: "yin" }
      ]
    },
    firstNames: {
      shared: [
        { t: "子豪", r: "zihao" }, { t: "思远", r: "siyuan" }, { t: "文博", r: "wenbo" }, { t: "锦程", r: "jincheng" },
        { t: "天宇", r: "tianyu" }, { t: "鸿飞", r: "hongfei" }, { t: "嘉诚", r: "jiacheng" }, { t: "振华", r: "zhenhua" },
        { t: "海涛", r: "haitao" }, { t: "永强", r: "yongqiang" }, { t: "欣悦", r: "xinyue" }, { t: "诗涵", r: "shihan" },
        { t: "雨晴", r: "yuqing" }, { t: "佳琪", r: "jiaqi" }, { t: "紫薇", r: "ziwei" }, { t: "梦洁", r: "mengjie" },
        { t: "雅婷", r: "yating" }, { t: "婉清", r: "wanqing" }, { t: "思琪", r: "siqi" }, { t: "若曦", r: "ruoxi" },
        { t: "凯", r: "kai" }, { t: "航", r: "hang" }, { t: "瑞", r: "rui" }, { t: "哲", r: "zhe" }
      ],
      unseen: [
        { t: "泽宇", r: "zeyu" }, { t: "景行", r: "jingxing" }, { t: "语嫣", r: "yuyan" },
        { t: "清晏", r: "qingyan" }, { t: "书航", r: "shuhang" }, { t: "乐瑶", r: "leyao" }
      ]
    },
    enFirstNames: {
      shared: ["Kevin", "Eric", "Jason", "Alex", "Brian", "Steven", "Grace", "Chloe", "Vivian", "Iris"],
      unseen: ["Claire", "Derek"]
    },
    companies: {
      shared: [
        { base: "华润星辰数据", suffix: "有限公司", en: "StarData Analytics Co., Ltd.", domain: "stardata-cn.com" },
        { base: "东海智联通信", suffix: "股份有限公司", en: "EastLink Telecom Corp.", domain: "eastlink-cn.com" },
        { base: "长风新材料科技", suffix: "有限公司", en: "Changfeng Materials Ltd.", domain: "cf-mat.cn" },
        { base: "启明云计算技术", suffix: "有限公司", en: "Qiming Cloud Tech Inc.", domain: "qimingcloud.cn" },
        { base: "宏远精密机电", suffix: "股份有限公司", en: "Hongyuan Precision Corp.", domain: "hy-precision.cn" },
        { base: "中科星图感知", suffix: "有限公司", en: "StarMap Sensing Ltd.", domain: "starmap-sense.cn" },
        { base: "天元生物医药", suffix: "股份有限公司", en: "Tianyuan BioPharma Inc.", domain: "tianyuanbio.cn" },
        { base: "聚能光伏能源", suffix: "有限公司", en: "Juneng Solar Energy Ltd.", domain: "junengsolar.cn" },
        { base: "信达供应链服务", suffix: "有限公司", en: "Xinda Supply Chain Ltd.", domain: "xinda-sc.cn" },
        { base: "博雅数字传媒", suffix: "有限公司", en: "Boya Digital Media Ltd.", domain: "boyamedia.cn" },
        { base: "海岳建筑工程设计", suffix: "有限公司", en: "Haiyue Architecture Ltd.", domain: "haiyuearch.cn" },
        { base: "智汇工业软件", suffix: "股份有限公司", en: "Zhihui Industrial Software", domain: "zhihui-sw.cn" },
        { base: "晨曦医疗器械", suffix: "有限公司", en: "Chenxi Medical Ltd.", domain: "chenximed.cn" },
        { base: "九州现代农科", suffix: "股份有限公司", en: "Jiuzhou AgriTech Corp.", domain: "jiuzhou-agri.cn" },
        { base: "万象智能机器人", suffix: "有限公司", en: "Wanxiang Robotics Ltd.", domain: "wx-robotics.cn" },
        { base: "鼎盛金融科技", suffix: "有限公司", en: "Dingsheng FinTech Ltd.", domain: "ds-fintech.cn" }
      ],
      unseen: [
        { base: "蓝鲸海洋工程", suffix: "有限公司", en: "BlueWhale Marine Ltd.", domain: "bluewhale-me.cn" },
        { base: "银河微电子", suffix: "股份有限公司", en: "Galaxy Microelectronics", domain: "galaxy-me.cn" },
        { base: "翠微生态科技", suffix: "有限公司", en: "Cuiwei EcoTech Ltd.", domain: "cuiwei-eco.cn" },
        { base: "凌云航空信息", suffix: "有限公司", en: "Lingyun AeroInfo Ltd.", domain: "lingyun-aero.cn" }
      ]
    },
    deptModifiers: {
      shared: ["数字化", "渠道业务", "核心研发", "品牌市场", "客户成功", "华东大区", "质量体系", "战略合作"],
      unseen: ["跨境电商", "生态创新"]
    },
    deptHeads: {
      shared: ["部", "中心", "处", "事业部"],
      unseen: ["研究院"]
    },
    titleModifiers: {
      shared: ["", "高级", "资深", "区域", "首席", "助理"],
      unseen: ["特聘", "联合"]
    },
    titleHeads: {
      shared: ["总监", "经理", "主管", "工程师", "顾问"],
      unseen: ["专家", "架构师"]
    },
    bilingualTitles: {
      shared: ["Senior Director", "Product Manager", "Principal Engineer", "Regional Lead", "Business Consultant"],
      unseen: ["Chief Architect", "Strategy Specialist"]
    },
    slogans: {
      shared: ["数字赋能产业，专业成就信赖。", "精工制造，致远未来。", "Innovation in Every Detail."],
      unseen: ["绿色智造，连接世界工业。"]
    },
    addresses: {
      shared: [
        { line1: "北京市朝阳区建国门外大街1号", line2: "国贸大厦A座26层2605室", telPre: "010-", mobPre: "+86 136 " },
        { line1: "上海市徐汇区漕河泾开发区桂平路391号", line2: "新漕河泾国际商务中心B座15楼", telPre: "021-", mobPre: "+86 137 " },
        { line1: "广东省深圳市福田区益田路5033号", line2: "平安金融中心南塔38层", telPre: "0755-", mobPre: "+86 188 " },
        { line1: "浙江省杭州市滨江区江南大道588号", line2: "恒鑫大厦主楼17层", telPre: "0571-", mobPre: "+86 158 " },
        { line1: "四川省成都市高新区天府大道中段666号", line2: "希顿国际广场C座2103室", telPre: "028-", mobPre: "+86 189 " }
      ],
      unseen: [
        { line1: "广东省广州市天河区珠江新城华夏路10号", line2: "富力中心19层1902室", telPre: "020-", mobPre: "+86 135 " },
        { line1: "江苏省南京市建邺区江东中路347号", line2: "国金中心一期14楼", telPre: "025-", mobPre: "+86 159 " }
      ]
    }
  },
  "zh-TW": {
    lastNames: {
      shared: [
        { t: "范", r: "fan" }, { t: "方", r: "fang" }, { t: "石", r: "shih" }, { t: "姚", r: "yao" },
        { t: "魏", r: "wei" }, { t: "薛", r: "hsueh" }, { t: "余", r: "yu" }, { t: "潘", r: "pan" },
        { t: "杜", r: "tu" }, { t: "戴", r: "tai" }, { t: "夏", r: "hsia" }, { t: "鍾", r: "chung" },
        { t: "汪", r: "wang" }, { t: "田", r: "tien" }, { t: "任", r: "jen" }, { t: "姜", r: "chiang" },
        { t: "孫", r: "sun" }, { t: "胡", r: "hu" }, { t: "朱", r: "chu" }, { t: "丁", r: "ting" },
        { t: "程", r: "cheng" }, { t: "傅", r: "fu" }, { t: "盧", r: "lu" }, { t: "蔣", r: "chiang" }
      ],
      unseen: [
        { t: "韓", r: "han" }, { t: "唐", r: "tang" }, { t: "馮", r: "feng" },
        { t: "董", r: "tung" }, { t: "袁", r: "yuan" }, { t: "鄧", r: "teng" }
      ]
    },
    firstNames: {
      shared: [
        { t: "建宏", r: "chienhung" }, { t: "文彥", r: "wenyen" }, { t: "宇翔", r: "yuhsiang" }, { t: "宗憲", r: "tsunghsien" },
        { t: "明哲", r: "mingche" }, { t: "政翰", r: "chenghan" }, { t: "威廷", r: "weiting" }, { t: "信宏", r: "hsinhung" },
        { t: "佳穎", r: "chiaying" }, { t: "佩蓉", r: "peijung" }, { t: "思穎", r: "szuying" }, { t: "雅雯", r: "yawen" },
        { t: "怡萱", r: "ihsuan" }, { t: "宜庭", r: "iting" }, { t: "婉婷", r: "wanting" }, { t: "家瑜", r: "chiayu" },
        { t: "品妤", r: "pinyu" }, { t: "郁婷", r: "yuting" }, { t: "翔宇", r: "hsiangyu" }, { t: "致遠", r: "chihyuan" },
        { t: "哲瑋", r: "chewei" }, { t: "育誠", r: "yucheng" }, { t: "宥廷", r: "yuting" }, { t: "品睿", r: "pinjui" }
      ],
      unseen: [
        { t: "昱翔", r: "yuhsiang" }, { t: "承澤", r: "chengtse" }, { t: "語彤", r: "yutung" },
        { t: "若晴", r: "joching" }, { t: "彥廷", r: "yenting" }, { t: "靜宜", r: "chingyi" }
      ]
    },
    enFirstNames: {
      shared: ["Marcus", "Daniel", "Dennis", "Raymond", "Howard", "Tiffany", "Stephanie", "Michelle", "Joanne", "Angela"],
      unseen: ["Cynthia", "Vincent"]
    },
    companies: {
      shared: [
        { base: "台達瑞光電", suffix: "股份有限公司", en: "DeltaRay Optronics Corp.", domain: "deltaray.com.tw" },
        { base: "寶島智慧製造", suffix: "股份有限公司", en: "Formosa Smart Mfg. Inc.", domain: "formosasmart.com.tw" },
        { base: "新創雲端系統", suffix: "有限公司", en: "InnoCloud Systems Ltd.", domain: "innocloud.com.tw" },
        { base: "永信精密工業", suffix: "股份有限公司", en: "YungHsin Precision Corp.", domain: "yunghsin.com.tw" },
        { base: "華新醫療生物科技", suffix: "股份有限公司", en: "Huaxin BioMed Inc.", domain: "huaxinbio.com.tw" },
        { base: "遠東綠能科技", suffix: "股份有限公司", en: "FarEast GreenTech Corp.", domain: "fe-greentech.com.tw" },
        { base: "宏達文創數位", suffix: "有限公司", en: "Hongda Digital Media Ltd.", domain: "hongdamedia.com.tw" },
        { base: "太平洋海運承攬", suffix: "股份有限公司", en: "Pacific Freight Corp.", domain: "pacfreight.com.hk" },
        { base: "香江國際資產管理", suffix: "有限公司", en: "Fragrant Harbor Asset Mgmt", domain: "fham.com.hk" },
        { base: "獅子山資訊安全", suffix: "有限公司", en: "LionRock CyberSec Ltd.", domain: "lionrocksec.com.hk" },
        { base: "南山建築工程顧問", suffix: "股份有限公司", en: "Nanshan Engineering Inc.", domain: "nanshaneng.com.tw" },
        { base: "東方之珠財富管理", suffix: "有限公司", en: "Orient Wealth Mgmt Ltd.", domain: "orientwealth.com.hk" },
        { base: "晨星半導體測試", suffix: "股份有限公司", en: "MorningStar Semi Test", domain: "ms-semi.com.tw" },
        { base: "海港城智慧零售", suffix: "有限公司", en: "Harbour Smart Retail Ltd.", domain: "hsretail.com.hk" },
        { base: "竹科晶圓設備", suffix: "股份有限公司", en: "Hsinchu Wafer Equip Inc.", domain: "hcwafer.com.tw" },
        { base: "中環商務法律顧問", suffix: "有限公司", en: "Central Legal Advisory", domain: "central-adv.com.hk" }
      ],
      unseen: [
        { base: "玉山雲圖測繪", suffix: "股份有限公司", en: "Yushan GeoMapping Corp.", domain: "yushangeo.com.tw" },
        { base: "太平山金融科技", suffix: "有限公司", en: "Peak FinTech Limited", domain: "peakfintech.com.hk" },
        { base: "日月潭觀光開發", suffix: "股份有限公司", en: "SunMoon Dev Corp.", domain: "sunmoondev.com.tw" },
        { base: "維多利亞生物醫學", suffix: "有限公司", en: "Victoria BioMed Ltd.", domain: "vicbiomed.com.hk" }
      ]
    },
    deptModifiers: {
      shared: ["數位金融", "亞太營運", "研發工程", "品牌行銷", "企業客戶", "資安合規", "供應鏈", "產品企劃"],
      unseen: ["永續發展", "智慧製造"]
    },
    deptHeads: {
      shared: ["部", "中心", "處", "組"],
      unseen: ["事業處"]
    },
    titleModifiers: {
      shared: ["", "資深", "首席", "執行", "副", "區域"],
      unseen: ["專案", "特約"]
    },
    titleHeads: {
      shared: ["總監", "經理", "協理", "顧問", "工程師"],
      unseen: ["分析師", "主管"]
    },
    bilingualTitles: {
      shared: ["Senior Vice President", "Product Director", "Lead Consultant", "Operations Manager", "Principal Engineer"],
      unseen: ["Sustainability Lead", "Strategy Analyst"]
    },
    slogans: {
      shared: ["專業誠信，放眼亞太市場。", "智慧創新，永續經營。", "Connecting Asia, Delivering Trust."],
      unseen: ["以科技力量守護每一份託付。"]
    },
    addresses: {
      shared: [
        { line1: "台北市松山區敦化北路168號", line2: "宏泰金融大樓11樓", telPre: "+886 2 ", mobPre: "+886 910 " },
        { line1: "新北市板橋區縣民大道二段7號", line2: "板橋車站辦公大樓16樓", telPre: "+886 2 ", mobPre: "+886 933 " },
        { line1: "新竹市東區公道五路二段158號", line2: "竹科創新園區B棟6樓", telPre: "+886 3 ", mobPre: "+886 955 " },
        { line1: "台中市西區公益路161號", line2: "勤美誠品辦公大樓14樓", telPre: "+886 4 ", mobPre: "+886 922 " },
        { line1: "香港灣仔港灣道18號", line2: "中環廣場42樓4203室", telPre: "+852 ", mobPre: "+852 9456 " }
      ],
      unseen: [
        { line1: "高雄市前鎮區成功二路88號", line2: "高雄軟體科技園區A棟9樓", telPre: "+886 7 ", mobPre: "+886 978 " },
        { line1: "香港金鐘道88號", line2: "太古廣場二座28樓2810室", telPre: "+852 ", mobPre: "+852 6789 " }
      ]
    }
  }
};

const PHONE_LABELS = {
  ja: {
    main: ["TEL ", "Tel. ", "T: ", "電話 "],
    direct: ["直通 ", "Direct ", "直通: "],
    mobile: ["携帯 ", "Mobile ", "携帯: "],
    fax: ["FAX ", "F: ", "Fax. "]
  },
  "zh-CN": {
    main: ["TEL ", "Tel. ", "T: ", "电话 "],
    direct: ["直通 ", "Direct ", "直线 "],
    mobile: ["手机 ", "Mobile ", "M: "],
    fax: ["FAX ", "F: ", "传真 "]
  },
  "zh-TW": {
    main: ["TEL ", "Tel. ", "T: ", "電話 "],
    direct: ["直通 ", "Direct ", "直通: "],
    mobile: ["手機 ", "Mobile ", "M: "],
    fax: ["FAX ", "F: ", "傳真 "]
  },
  en: {
    main: ["TEL ", "Tel. ", "T: ", "T. "],
    direct: ["Direct: ", "DID: ", "D.L. "],
    mobile: ["Mobile: ", "Cell: ", "M: "],
    fax: ["FAX ", "F: ", "Fax. "]
  }
};

const DEPT_TITLE_SEPS = [" ", "\u3000", " | ", " / ", "・", "／"];
const URL_LABELS = ["", "URL: ", "Web: ", "HP: "];

function formatPhone(rng, lang, pre) {
  const d4 = () => String(1000 + Math.floor(rng() * 9000));
  const d3 = () => String(100 + Math.floor(rng() * 900));
  if (lang === "ja") {
    if (pre === "090-" || pre === "080-" || pre === "070-") {
      return `${pre}${d4()}-${d4()}`;
    }
    return `${pre}${d4()}-${d4()}`;
  }
  if (lang === "zh-CN") {
    if (pre.startsWith("+86 ")) {
      return `${pre}${d4()} ${d4()}`;
    }
    return `${pre}${d4()}${d4()}`;
  }
  if (lang === "zh-TW") {
    if (pre.startsWith("+886 9")) {
      return `${pre}${d3()} ${d3()}`;
    }
    return `${pre}${d4()} ${d4()}`;
  }
  // en
  if (pre.startsWith("+44 7700 ")) {
    return `${pre}${d4()}`;
  }
  return `${pre}${d4()}`;
}

function buildDepartment(rng, lang, allowUnseen, preferUnseen) {
  const v = S53_VOCAB[lang];
  let modPool = v.deptModifiers.shared;
  let headPool = v.deptHeads.shared;
  let usedUnseen = false;
  if (allowUnseen && (preferUnseen || rng() < 0.35)) {
    if (rng() < 0.6) {
      modPool = v.deptModifiers.unseen;
      usedUnseen = true;
    } else {
      headPool = v.deptHeads.unseen;
      usedUnseen = true;
    }
  }
  const mod = pickFrom(rng, modPool);
  const head = pickFrom(rng, headPool);
  const text = lang === "en" ? `${mod} ${head}` : `${mod}${head}`;
  return { text, mod, head, usedUnseen };
}

function buildSingleTitle(rng, lang, allowUnseen, preferUnseen, excludeText) {
  const v = S53_VOCAB[lang];
  for (let tries = 0; tries < 20; tries++) {
    let modPool = v.titleModifiers.shared;
    let headPool = v.titleHeads.shared;
    let usedUnseen = false;
    if (allowUnseen && (preferUnseen || rng() < 0.35)) {
      if (rng() < 0.5) {
        modPool = v.titleModifiers.unseen;
        usedUnseen = true;
      } else {
        headPool = v.titleHeads.unseen;
        usedUnseen = true;
      }
    }
    const mod = pickFrom(rng, modPool);
    const head = pickFrom(rng, headPool);
    const text = !mod ? head : (lang === "en" ? `${mod} ${head}` : `${mod}${head}`);
    if (text !== excludeText) {
      return { text, mod, head, usedUnseen };
    }
  }
  const fallbackMod = v.titleModifiers.shared[1];
  const fallbackHead = v.titleHeads.shared[0];
  return {
    text: lang === "en" ? `${fallbackMod} ${fallbackHead}` : `${fallbackMod}${fallbackHead}`,
    mod: fallbackMod,
    head: fallbackHead,
    usedUnseen: false
  };
}

function assignBucketTemplates(rng, lang, setName, count) {
  const templates = [];
  if (setName === "tune") {
    const pool = lang === "ja"
      ? [...S53_SEEN_TEMPLATES_COMMON, S53_JA_VERTICAL_TEMPLATE]
      : S53_SEEN_TEMPLATES_COMMON.slice();
    for (let i = 0; i < count; i++) {
      templates.push(pool[i % pool.length]);
    }
  } else {
    // val / holdout: 所有模板（含 S53_T7_UNSEEN_CORNER）必须出现
    const pool = lang === "ja"
      ? [...S53_SEEN_TEMPLATES_COMMON, S53_UNSEEN_TEMPLATE, S53_JA_VERTICAL_TEMPLATE]
      : [...S53_SEEN_TEMPLATES_COMMON, S53_UNSEEN_TEMPLATE];
    for (let i = 0; i < count; i++) {
      templates.push(pool[i % pool.length]);
    }
  }
  return shuffleWithRng(rng, templates);
}

function isFeatureCompatible(featList, cand) {
  if (featList.includes(cand)) return false;
  if (cand === "title_only" && (featList.includes("dept_title_one_line") || featList.includes("title_before_dept"))) {
    return false;
  }
  if ((cand === "dept_title_one_line" || cand === "title_before_dept") && featList.includes("title_only")) {
    return false;
  }
  return true;
}

function assignBucketFeatures(rng, lang, setName, count) {
  const applicable = S53_APPLICABLE_FEATURES[lang];
  const minCount = setName === "tune" ? 8 : 3;
  const featureSets = Array.from({ length: count }, () => []);

  // 第一步：保证每个适用特征达到下限（tune >= 8，val/holdout >= 3）
  const order = shuffleWithRng(rng, applicable);
  for (const feat of order) {
    let assigned = 0;
    const indices = shuffleWithRng(rng, Array.from({ length: count }, (_, i) => i));
    // 优先填尚未满 2 个特征的卡，避免某张卡提前塞满
    indices.sort((a, b) => featureSets[a].length - featureSets[b].length);
    for (const idx of indices) {
      if (assigned >= minCount) break;
      if (featureSets[idx].length >= 3) continue;
      if (!isFeatureCompatible(featureSets[idx], feat)) continue;
      featureSets[idx].push(feat);
      assigned++;
    }
    if (assigned < minCount) {
      throw new Error(`特征下限无法满足: ${setName}/${lang}/${feat}`);
    }
  }

  // 第二步：保证每张卡至少 1 个、至多 3 个特征，并随机补全 1-3 个
  for (let i = 0; i < count; i++) {
    const targetLen = Math.max(featureSets[i].length, 1 + Math.floor(rng() * 3));
    const shuffledPool = shuffleWithRng(rng, applicable);
    for (const cand of shuffledPool) {
      if (featureSets[i].length >= targetLen) break;
      if (isFeatureCompatible(featureSets[i], cand)) {
        featureSets[i].push(cand);
      }
    }
    featureSets[i].sort();
  }

  return shuffleWithRng(rng, featureSets);
}

function buildSplitCases(setName, seed, usedPairs) {
  const rng = createRng(seed);
  const allowUnseen = setName !== "tune";
  const splitList = [];

  for (const lang of S53_LANGS) {
    const count = S53_SET_QUOTAS[setName];
    const templates = assignBucketTemplates(rng, lang, setName, count);
    const featAssignments = assignBucketFeatures(rng, lang, setName, count);
    const v = S53_VOCAB[lang];

    for (let i = 0; i < count; i++) {
      const template_id = templates[i];
      const features = featAssignments[i];
      const pal = S53_PALETTES[Math.floor(rng() * S53_PALETTES.length)];
      const preferUnseen = allowUnseen && (i % 2 === 0);

      // 姓名与公司选择（确保跨三份、且与基础公司名组合全局唯一）
      let lnObj, fnObj, coObj, fullNameStr, lastName, firstName, middleInitial = "", emailUser = "";
      let coDisplay = "";
      let enNameStr = "";
      let usedUnseenName = false;
      let usedUnseenCo = false;

      for (let attempt = 0; attempt < 200; attempt++) {
        const useUnseenLn = allowUnseen && (preferUnseen && attempt === 0 ? rng() < 0.45 : rng() < 0.30);
        const useUnseenFn = allowUnseen && (preferUnseen && attempt === 0 ? rng() < 0.45 : rng() < 0.30);
        const useUnseenCo = allowUnseen && (preferUnseen && attempt === 0 ? rng() < 0.45 : rng() < 0.30);

        const lnPool = useUnseenLn ? v.lastNames.unseen : v.lastNames.shared;
        const fnPool = useUnseenFn ? v.firstNames.unseen : v.firstNames.shared;
        const coPool = useUnseenCo ? v.companies.unseen : v.companies.shared;

        lnObj = pickFrom(rng, lnPool);
        fnObj = pickFrom(rng, fnPool);
        coObj = pickFrom(rng, coPool);

        usedUnseenName = useUnseenLn || useUnseenFn;
        usedUnseenCo = useUnseenCo;

        if (lang === "en") {
          const fnBase = fnObj;
          const lnBase = lnObj;
          middleInitial = features.includes("name_middle_initial") ? pickFrom(rng, v.middleInitials) : "";
          const rawFirst = middleInitial ? `${fnBase} ${middleInitial}` : fnBase;
          const rawLast = lnBase;
          if (features.includes("name_all_caps")) {
            firstName = rawFirst.toUpperCase();
            lastName = rawLast.toUpperCase();
          } else {
            firstName = rawFirst;
            lastName = rawLast;
          }
          fullNameStr = `${firstName} ${lastName}`;
          emailUser = `${fnBase.toLowerCase()}.${lnBase.toLowerCase()}`;
        } else {
          lastName = lnObj.t;
          firstName = fnObj.t;
          fullNameStr = lang === "ja" ? `${lastName} ${firstName}` : `${lastName}${firstName}`;
          emailUser = `${fnObj.r}.${lnObj.r}`;
          if (lang === "ja") {
            enNameStr = `${fnObj.r.charAt(0).toUpperCase() + fnObj.r.slice(1)} ${lnObj.r.charAt(0).toUpperCase() + lnObj.r.slice(1)}`;
          } else {
            const enFnPool = (allowUnseen && rng() < 0.3) ? v.enFirstNames.unseen : v.enFirstNames.shared;
            const enFn = pickFrom(rng, enFnPool);
            const enLn = lnObj.r.charAt(0).toUpperCase() + lnObj.r.slice(1);
            enNameStr = `${enFn} ${enLn}`;
          }
        }

        const pairKey = `${lang}|${fullNameStr.toLowerCase()}|${coObj.base}`;
        if (!usedPairs.has(pairKey)) {
          usedPairs.add(pairKey);
          break;
        }
        if (attempt === 199) {
          throw new Error(`无法找到不重复的 (姓名, 公司) 组合: ${setName}/${lang}/${i}`);
        }
      }

      if (features.includes("company_no_suffix")) {
        coDisplay = coObj.base;
      } else if (coObj.prefixSuffix) {
        coDisplay = `${coObj.suffix}${coObj.base}`;
      } else {
        coDisplay = lang === "en" ? `${coObj.base} ${coObj.suffix}` : `${coObj.base}${coObj.suffix}`;
      }

      // 部门与职位
      let deptStr = "";
      let deptMeta = null;
      if (!features.includes("title_only")) {
        deptMeta = buildDepartment(rng, lang, allowUnseen, preferUnseen);
        deptStr = deptMeta.text;
      }

      const ti1 = buildSingleTitle(rng, lang, allowUnseen, preferUnseen, "");
      let ti2 = null;
      if (features.includes("multi_title")) {
        ti2 = buildSingleTitle(rng, lang, allowUnseen, preferUnseen, ti1.text);
      }
      const titleExpected = ti2 ? `${ti1.text}\n${ti2.text}` : ti1.text;
      const multiTitleInline = ti2 && (rng() < 0.45);
      const multiTitleSep = lang === "ja" || lang === "zh-CN" || lang === "zh-TW"
        ? pickFrom(rng, ["・", " / ", "、"])
        : pickFrom(rng, [" / ", " | ", ", "]);
      const deptTitleSep = pickFrom(rng, DEPT_TITLE_SEPS);

      // 双语副行（ja, zh-CN, zh-TW）
      let bilingualCo = "";
      let bilingualTitle = "";
      let bilingualName = "";
      if (features.includes("zh_with_en_name")) {
        bilingualName = enNameStr;
      }
      if (features.includes("bilingual")) {
        const mode = Math.floor(rng() * 3);
        if (mode === 0) {
          bilingualCo = coObj.en;
        } else if (mode === 1) {
          const btPool = (allowUnseen && rng() < 0.35) ? v.bilingualTitles.unseen : v.bilingualTitles.shared;
          bilingualTitle = pickFrom(rng, btPool);
        } else {
          bilingualCo = coObj.en;
          if (!bilingualName) bilingualName = enNameStr;
        }
      }

      // 口号（装饰文本，不进 expected）
      let sloganStr = "";
      if (rng() < 0.35) {
        const slPool = (allowUnseen && rng() < 0.25) ? v.slogans.unseen : v.slogans.shared;
        sloganStr = pickFrom(rng, slPool);
      }

      // 地址
      const addrPool = (allowUnseen && (preferUnseen || rng() < 0.35)) ? v.addresses.unseen : v.addresses.shared;
      const addrObj = pickFrom(rng, addrPool);
      const isTwoLineAddr = features.includes("addr_two_lines");
      const addrLine1 = addrObj.line1;
      const addrLine2 = addrObj.line2;
      const addrExpected = `${addrLine1} ${addrLine2}`;

      // 电话 / 直通 / 手机 / 传真
      const labels = PHONE_LABELS[lang];
      const mainNum = formatPhone(rng, lang, addrObj.telPre);
      let directNum = "";
      let mobileNum = "";
      let faxNum = "";
      if (features.includes("multi_phone")) {
        const extras = shuffleWithRng(rng, ["direct", "mobile", "fax"]);
        const extraCount = 1 + Math.floor(rng() * 3); // 含 main 共 2-4 个号码
        for (let k = 0; k < extraCount; k++) {
          const kind = extras[k];
          if (kind === "direct") directNum = formatPhone(rng, lang, addrObj.telPre);
          else if (kind === "mobile") mobileNum = formatPhone(rng, lang, addrObj.mobPre);
          else if (kind === "fax") faxNum = formatPhone(rng, lang, addrObj.telPre);
        }
      }

      const mainLabel = pickFrom(rng, labels.main);
      const directLabel = directNum ? pickFrom(rng, labels.direct) : "";
      const mobileLabel = mobileNum ? pickFrom(rng, labels.mobile) : "";
      const faxLabel = faxNum ? pickFrom(rng, labels.fax) : "";

      // 邮箱与网址
      const emailStr = `${emailUser}@${coObj.domain}`;
      let webStr = "";
      let webLabel = "";
      if (features.includes("with_url")) {
        webStr = rng() < 0.5 ? `https://www.${coObj.domain}` : `www.${coObj.domain}`;
        webLabel = pickFrom(rng, URL_LABELS);
      }

      // 字体尺寸（确保 company_hero 严格满足 coFontSize > nameFontSize）
      const isHeroCo = features.includes("company_hero");
      const nameFontSize = isHeroCo ? 50 : 72;
      const coFontSize = isHeroCo ? 68 : 44;

      // 物理拍摄扰动参数（clean 约 20%，其余 80% 启用完整重度扰动）
      const isClean = rng() < 0.2;
      let distortion;
      if (isClean) {
        distortion = {
          type: "clean",
          jpeg_quality: Number((0.86 + rng() * 0.04).toFixed(2))
        };
      } else {
        const sign = rng() < 0.5 ? -1 : 1;
        const rotDeg = Number((sign * (1.5 + rng() * 2.5)).toFixed(2)); // ±1.5..4.0°
        const blurPx = Number((0.6 + rng() * 0.8).toFixed(2)); // 0.6..1.4px
        const noiseLevel = Number((0.04 + rng() * 0.05).toFixed(3));
        const bgTones = ["#d6d3cd", "#cbd5e1", "#d4c9b8", "#cbd0d6", "#e2ddd5"];
        const cornerPct = () => [
          Number(((rng() - 0.5) * 0.036).toFixed(4)), // <= ±1.8% (< 2%)
          Number(((rng() - 0.5) * 0.036).toFixed(4))
        ];
        distortion = {
          type: "photo",
          rotation_deg: rotDeg,
          blur_px: blurPx,
          noise_level: noiseLevel,
          shadow_type: rng() < 0.5 ? "radial" : "linear",
          perspective_pct: {
            tl: cornerPct(),
            tr: cornerPct(),
            br: cornerPct(),
            bl: cornerPct()
          },
          margin_px: Math.round(96 + rng() * 32), // 96..128px 留边
          bg_tone: pickFrom(rng, bgTones),
          jpeg_quality: Number((0.80 + rng() * 0.10).toFixed(2))
        };
      }

      const expected = {
        lastName,
        firstName,
        lastNameKana: "", // ja 不印假名行，全部置空
        firstNameKana: "",
        company: coDisplay,
        department: deptStr,
        title: titleExpected,
        phoneMain: mainNum,
        phoneDirect: directNum,
        phoneMobile: mobileNum,
        fax: faxNum,
        email: emailStr,
        website: webStr,
        address: addrExpected,
        extraNotes: ""
      };

      const render = {
        co: coDisplay,
        bilingualCo,
        slogan: sloganStr,
        dept: deptStr,
        titles: ti2 ? [ti1.text, ti2.text] : [ti1.text],
        multiTitleInline,
        multiTitleSep,
        deptTitleSep,
        bilingualTitle,
        name: fullNameStr,
        bilingualName,
        addrLine1,
        addrLine2,
        isTwoLineAddr,
        addrSingle: addrExpected,
        mainLine: `${mainLabel}${mainNum}`,
        directLine: directNum ? `${directLabel}${directNum}` : "",
        mobileLine: mobileNum ? `${mobileLabel}${mobileNum}` : "",
        faxLine: faxNum ? `${faxLabel}${faxNum}` : "",
        emailLine: `E-mail: ${emailStr}`,
        webLine: webStr ? `${webLabel}${webStr}` : "",
        nameFontSize,
        coFontSize,
        decorativeTexts: [sloganStr, bilingualCo, bilingualTitle, bilingualName].filter(Boolean)
      };

      splitList.push({
        set: setName,
        lang,
        template_id,
        features,
        palette: pal,
        distortion,
        origin: "s53",
        expected,
        render,
        _meta: {
          usedUnseenName,
          usedUnseenCo,
          deptMod: deptMeta ? deptMeta.mod : "",
          deptHead: deptMeta ? deptMeta.head : "",
          titleMods: ti2 ? [ti1.mod, ti2.mod] : [ti1.mod],
          titleHeads: ti2 ? [ti1.head, ti2.head] : [ti1.head]
        }
      });
    }
  }
  return splitList;
}

function build600Cases() {
  const usedPairs = new Set();
  const tuneCases = buildSplitCases("tune", S53_SEEDS.tune, usedPairs);
  const valCases = buildSplitCases("val", S53_SEEDS.val, usedPairs);
  const holdoutCases = buildSplitCases("holdout", S53_SEEDS.holdout, usedPairs);

  const combined = [...tuneCases, ...valCases, ...holdoutCases];
  const shuffleRng = createRng(S53_SEEDS.shuffle);
  const shuffled = shuffleWithRng(shuffleRng, combined);

  return shuffled.map((item, idx) => {
    const id = "s53_" + String(idx + 1).padStart(4, "0");
    return {
      id,
      image_filename: `${id}.jpg`,
      ...item
    };
  });
}

// --- 渲染辅助（纯 Canvas 2D 接口，不依赖具体 canvas 库）---

function resolveFont(fontResolver, isBold) {
  if (typeof fontResolver === "function") return fontResolver(isBold);
  return isBold ? "bold sans-serif" : "sans-serif";
}

function setCanvasFont(ctx, fontSize, isBold, fontResolver) {
  const family = resolveFont(fontResolver, isBold);
  const weightPrefix = typeof fontResolver === "function" ? "" : (isBold ? "bold " : "");
  ctx.font = `${weightPrefix}${fontSize}px ${family}`;
}

function drawFittedText(ctx, text, x, y, maxWidth, fontSize, isBold, color, fontResolver, align = "left") {
  if (!text) return 0;
  let fs = Math.max(20, fontSize);
  setCanvasFont(ctx, fs, isBold, fontResolver);
  let w = ctx.measureText(text).width;
  while (w > maxWidth && fs > 20) {
    fs = Math.max(20, fs - 2);
    setCanvasFont(ctx, fs, isBold, fontResolver);
    w = ctx.measureText(text).width;
  }
  ctx.fillStyle = color;
  ctx.textAlign = align;
  ctx.fillText(text, x, y);
  ctx.textAlign = "left";
  return fs;
}

function drawVerticalColumn(ctx, text, x, startY, maxH, fontSize, isBold, color, fontResolver) {
  if (!text) return;
  const chars = Array.from(text);
  let fs = fontSize;
  let step = fs * 1.15;
  while (chars.length * step > maxH && fs > 18) {
    fs -= 2;
    step = fs * 1.15;
  }
  const family = resolveFont(fontResolver, isBold);
  const weightPrefix = typeof fontResolver === "function" ? "" : (isBold ? "bold " : "");
  ctx.font = `${weightPrefix}${fs}px ${family}`;
  ctx.fillStyle = color;
  ctx.textAlign = "center";
  let y = startY;
  for (const ch of chars) {
    if (ch === " " || ch === "\u3000") {
      y += fs * 0.65;
      continue;
    }
    if (ch === "ー" || ch === "―" || ch === "－") {
      ctx.save();
      ctx.translate(x, y - fs * 0.32);
      ctx.rotate(Math.PI / 2);
      ctx.fillText(ch, 0, fs * 0.32);
      ctx.restore();
    } else {
      ctx.fillText(ch, x, y);
    }
    y += step;
  }
  ctx.textAlign = "left";
}

function buildRoleLines(card) {
  const r = card.render;
  const feats = card.features;
  const lines = [];
  const titleText = r.titles.length > 1 && r.multiTitleInline
    ? r.titles.join(r.multiTitleSep)
    : null;

  if (feats.includes("title_only")) {
    if (titleText) {
      lines.push({ text: titleText, bold: true, role: "title" });
    } else {
      for (const t of r.titles) lines.push({ text: t, bold: true, role: "title" });
    }
  } else if (feats.includes("dept_title_one_line")) {
    const tStr = r.titles.join(r.multiTitleSep);
    const combined = feats.includes("title_before_dept")
      ? `${tStr}${r.deptTitleSep}${r.dept}`
      : `${r.dept}${r.deptTitleSep}${tStr}`;
    lines.push({ text: combined, bold: false, role: "dept_title" });
  } else if (feats.includes("title_before_dept")) {
    if (titleText) lines.push({ text: titleText, bold: true, role: "title" });
    else for (const t of r.titles) lines.push({ text: t, bold: true, role: "title" });
    if (r.dept) lines.push({ text: r.dept, bold: false, role: "dept" });
  } else {
    if (r.dept) lines.push({ text: r.dept, bold: false, role: "dept" });
    if (titleText) lines.push({ text: titleText, bold: true, role: "title" });
    else for (const t of r.titles) lines.push({ text: t, bold: true, role: "title" });
  }

  if (r.bilingualTitle) {
    lines.push({ text: r.bilingualTitle, bold: false, role: "bilingual_title" });
  }
  return lines;
}

function resolveContactGroups(ctx, card, fontResolver, maxW) {
  const r = card.render;
  const left = [r.mainLine, r.directLine, r.mobileLine, r.faxLine].filter(Boolean);
  const right = [r.emailLine, r.webLine].filter(Boolean);
  if (r.isTwoLineAddr) {
    if (r.addrLine1) right.push(r.addrLine1);
    if (r.addrLine2) right.push(r.addrLine2);
  } else if (r.addrSingle) {
    setCanvasFont(ctx, 20, false, fontResolver);
    if (ctx.measureText(r.addrSingle).width > maxW && r.addrLine1 && r.addrLine2) {
      right.push(r.addrLine1, r.addrLine2);
    } else {
      right.push(r.addrSingle);
    }
  }
  return { left, right };
}

function drawContactBlockTwoCol(ctx, card, pal, fontResolver, leftX, rightX, startY, maxH, colW) {
  const { left, right } = resolveContactGroups(ctx, card, fontResolver, colW);
  const maxRows = Math.max(left.length, right.length, 1);
  const step = Math.min(38, Math.floor(maxH / maxRows));
  const fs = Math.min(24, Math.max(20, step - 10));
  for (let i = 0; i < left.length; i++) {
    drawFittedText(ctx, left[i], leftX, startY + i * step, colW, fs, false, pal.secondary, fontResolver, "left");
  }
  for (let i = 0; i < right.length; i++) {
    drawFittedText(ctx, right[i], rightX, startY + i * step, colW, fs, false, pal.secondary, fontResolver, "left");
  }
}

function drawContactBlockSingleCol(ctx, card, pal, fontResolver, x, startY, maxH, maxW, align = "left") {
  const { left, right } = resolveContactGroups(ctx, card, fontResolver, maxW);
  const all = [...left, ...right];
  const step = Math.min(38, Math.floor(maxH / Math.max(all.length, 1)));
  const fs = Math.min(25, Math.max(20, step - 10));
  for (let i = 0; i < all.length; i++) {
    drawFittedText(ctx, all[i], x, startY + i * step, maxW, fs, false, pal.secondary, fontResolver, align);
  }
}

function drawIdentityBlock(ctx, card, pal, fontResolver, x, startY, maxW, align = "left") {
  const r = card.render;
  const roleLines = buildRoleLines(card);
  let y = startY;
  const isHeroCo = card.features.includes("company_hero");
  const nameFs = r.nameFontSize;
  const roleFs = isHeroCo ? 26 : 28;
  const roleStep = 36;

  for (const rl of roleLines) {
    drawFittedText(ctx, rl.text, x, y, maxW, rl.role === "bilingual_title" ? 22 : roleFs, rl.bold, pal.secondary, fontResolver, align);
    y += roleStep;
  }
  y += 14 + Math.round(nameFs * 0.85);
  drawFittedText(ctx, r.name, x, y, maxW, nameFs, true, pal.primary, fontResolver, align);
  if (r.bilingualName) {
    y += 44;
    drawFittedText(ctx, r.bilingualName, x, y, maxW, 25, false, pal.secondary, fontResolver, align);
  }
  return y;
}

const S53_TEMPLATES = {
  S53_T1_LEFT_BAR(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(88, 74, 10, 120);

    drawFittedText(ctx, r.co, 124, 134, w - 220, r.coFontSize, true, pal.primary, fontResolver);
    let topY = 178;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 124, topY, w - 220, 24, false, pal.secondary, fontResolver);
      topY += 34;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 124, topY, w - 220, 22, false, pal.accent, fontResolver);
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, 124, 285, w - 220, "left");
    ctx.fillStyle = "#cbd5e1";
    ctx.fillRect(124, 580, w - 248, 2);
    drawContactBlockTwoCol(ctx, card, pal, fontResolver, 124, 780, 635, 230, 620);
  },

  S53_T2_TOP_BAND(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    const bandH = 228;
    ctx.fillStyle = pal.brandBg;
    ctx.fillRect(0, 0, w, bandH);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(0, bandH - 6, w, 6);
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, bandH, w, h - bandH);

    const bandTextColor = pal.brandText || pal.primary;
    drawFittedText(ctx, r.co, 110, 115, w - 220, r.coFontSize, true, bandTextColor, fontResolver);
    let subY = 165;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 110, subY, w - 220, 24, false, bandTextColor, fontResolver);
      subY += 32;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 110, subY, w - 220, 22, false, pal.accent, fontResolver);
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, 110, 315, w - 220, "left");
    drawContactBlockTwoCol(ctx, card, pal, fontResolver, 110, 770, 625, 240, 630);
  },

  S53_T3_CENTER_CLEAN(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(0, 0, w, 14);

    drawFittedText(ctx, r.co, w / 2, 115, w - 200, r.coFontSize, true, pal.primary, fontResolver, "center");
    let topY = 158;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, w / 2, topY, w - 220, 23, false, pal.secondary, fontResolver, "center");
      topY += 32;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, w / 2, topY, w - 220, 22, false, pal.accent, fontResolver, "center");
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, w / 2, 260, w - 220, "center");
    ctx.fillStyle = "#e2e8f0";
    ctx.fillRect(180, 565, w - 360, 2);
    drawContactBlockTwoCol(ctx, card, pal, fontResolver, 130, 780, 620, 245, 620);
  },

  S53_T4_RIGHT_ACCENT(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(w - 28, 0, 28, h);

    const rx = w - 105;
    drawFittedText(ctx, r.co, rx, 120, w - 220, r.coFontSize, true, pal.primary, fontResolver, "right");
    let topY = 165;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, rx, topY, w - 220, 23, false, pal.secondary, fontResolver, "right");
      topY += 32;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, rx, topY, w - 220, 22, false, pal.accent, fontResolver, "right");
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, rx, 265, w - 220, "right");
    drawContactBlockSingleCol(ctx, card, pal, fontResolver, rx, 580, 285, w - 220, "right");
  },

  S53_T5_SPLIT_PANEL(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    const colW = 520;
    ctx.fillStyle = pal.brandBg;
    ctx.fillRect(0, 0, colW, h);
    ctx.fillStyle = pal.bg;
    ctx.fillRect(colW, 0, w - colW, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(colW - 8, 0, 8, h);

    const bandTextColor = pal.brandText || pal.primary;
    drawFittedText(ctx, r.co, 64, 170, colW - 110, Math.min(r.coFontSize, 52), true, bandTextColor, fontResolver);
    let sideY = 225;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 64, sideY, colW - 110, 22, false, bandTextColor, fontResolver);
      sideY += 38;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 64, sideY, colW - 110, 21, false, pal.accent, fontResolver);
    }

    const rx = colW + 76;
    const rightW = w - rx - 76;
    drawIdentityBlock(ctx, card, pal, fontResolver, rx, 155, rightW, "left");
    drawContactBlockSingleCol(ctx, card, pal, fontResolver, rx, 495, 360, rightW, "left");
  },

  S53_T6_HERO_HEADER(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);

    if (card.features.includes("company_hero")) {
      // company_hero：公司大号标题置顶
      drawFittedText(ctx, r.co, 110, 140, w - 220, r.coFontSize, true, pal.primary, fontResolver);
      let y = 185;
      if (r.bilingualCo) {
        drawFittedText(ctx, r.bilingualCo, 110, y, w - 220, 24, false, pal.secondary, fontResolver);
        y += 32;
      }
      if (r.slogan) {
        drawFittedText(ctx, r.slogan, 110, y, w - 220, 22, false, pal.accent, fontResolver);
      }
      ctx.fillStyle = pal.accent;
      ctx.fillRect(110, 245, w - 220, 4);
      drawIdentityBlock(ctx, card, pal, fontResolver, 110, 310, w - 220, "left");
      drawContactBlockTwoCol(ctx, card, pal, fontResolver, 110, 770, 610, 245, 630);
    } else {
      // 标准顶部姓名大标题
      drawFittedText(ctx, r.name, 110, 155, w - 220, r.nameFontSize, true, pal.primary, fontResolver);
      let y = 205;
      if (r.bilingualName) {
        drawFittedText(ctx, r.bilingualName, 110, y, w - 220, 26, false, pal.secondary, fontResolver);
        y += 38;
      }
      const roleLines = buildRoleLines(card);
      for (const rl of roleLines) {
        drawFittedText(ctx, rl.text, 110, y, w - 220, 28, rl.bold, pal.accent, fontResolver);
        y += 36;
      }
      ctx.fillStyle = "#cbd5e1";
      ctx.fillRect(110, 390, w - 220, 3);
      drawFittedText(ctx, r.co, 110, 465, w - 220, r.coFontSize, true, pal.primary, fontResolver);
      let cy = 505;
      if (r.bilingualCo) {
        drawFittedText(ctx, r.bilingualCo, 110, cy, w - 220, 22, false, pal.secondary, fontResolver);
        cy += 30;
      }
      if (r.slogan) {
        drawFittedText(ctx, r.slogan, 110, cy, w - 220, 21, false, pal.secondary, fontResolver);
      }
      drawContactBlockTwoCol(ctx, card, pal, fontResolver, 110, 770, 605, 250, 630);
    }
  },

  S53_T7_UNSEEN_CORNER(ctx, w, h, card, pal, fontResolver) {
    // 仅出现在 val 与 holdout 的未见模板：双角斜切几何装饰 + 内框 + 底栏
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);

    ctx.fillStyle = pal.accent;
    ctx.beginPath();
    ctx.moveTo(0, 0);
    ctx.lineTo(240, 0);
    ctx.lineTo(0, 180);
    ctx.closePath();
    ctx.fill();

    ctx.fillStyle = pal.brandBg;
    ctx.beginPath();
    ctx.moveTo(w, h);
    ctx.lineTo(w - 320, h);
    ctx.lineTo(w, h - 220);
    ctx.closePath();
    ctx.fill();

    ctx.strokeStyle = "#cbd5e1";
    ctx.lineWidth = 3;
    ctx.strokeRect(48, 48, w - 96, h - 96);

    drawFittedText(ctx, r.co, 160, 130, w - 280, r.coFontSize, true, pal.primary, fontResolver);
    let topY = 172;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 160, topY, w - 280, 23, false, pal.secondary, fontResolver);
      topY += 32;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 160, topY, w - 280, 21, false, pal.accent, fontResolver);
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, 160, 275, w - 300, "left");
    drawContactBlockTwoCol(ctx, card, pal, fontResolver, 160, 780, 580, 240, 580);
  },

  S53_T8_JA_VERTICAL(ctx, w, h, card, pal, fontResolver) {
    // 日文竖排模板 (914 x 1600)
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(0, 0, w, 16);

    const maxVertH = 770;
    const isHeroCo = card.features.includes("company_hero");
    drawVerticalColumn(ctx, r.co, w - 125, 110, maxVertH, isHeroCo ? 52 : 42, true, pal.primary, fontResolver);

    let colX = w - 225;
    const feats = card.features;
    if (feats.includes("dept_title_one_line")) {
      const tStr = r.titles.join(r.multiTitleSep);
      const combined = feats.includes("title_before_dept")
        ? `${tStr}${r.deptTitleSep}${r.dept}`
        : `${r.dept}${r.deptTitleSep}${tStr}`;
      drawVerticalColumn(ctx, combined, colX, 150, maxVertH - 40, 28, false, pal.secondary, fontResolver);
      colX -= 80;
    } else if (feats.includes("title_before_dept")) {
      for (const t of r.titles) {
        drawVerticalColumn(ctx, t, colX, 150, maxVertH - 40, 28, true, pal.accent, fontResolver);
        colX -= 65;
      }
      if (r.dept) {
        drawVerticalColumn(ctx, r.dept, colX, 150, maxVertH - 40, 26, false, pal.secondary, fontResolver);
        colX -= 70;
      }
    } else {
      if (r.dept) {
        drawVerticalColumn(ctx, r.dept, colX, 150, maxVertH - 40, 26, false, pal.secondary, fontResolver);
        colX -= 70;
      }
      for (const t of r.titles) {
        drawVerticalColumn(ctx, t, colX, 150, maxVertH - 40, 28, true, pal.accent, fontResolver);
        colX -= 65;
      }
    }

    const nameX = Math.min(colX - 45, w - 470);
    drawVerticalColumn(ctx, r.name, nameX, 170, maxVertH - 60, isHeroCo ? 46 : 74, true, pal.primary, fontResolver);

    // 英文副行与口号横向放在中段，保证英文字母易读
    let midY = 935;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 80, midY, w - 160, 24, false, pal.secondary, fontResolver);
      midY += 36;
    }
    if (r.bilingualTitle) {
      drawFittedText(ctx, r.bilingualTitle, 80, midY, w - 160, 24, false, pal.secondary, fontResolver);
      midY += 36;
    }
    if (r.bilingualName) {
      drawFittedText(ctx, r.bilingualName, 80, midY, w - 160, 24, false, pal.secondary, fontResolver);
      midY += 36;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 80, midY, w - 160, 22, false, pal.accent, fontResolver);
      midY += 36;
    }

    ctx.fillStyle = "#cbd5e1";
    ctx.fillRect(80, Math.max(midY + 6, 1020), w - 160, 2);
    const contactStartY = Math.max(midY + 48, 1065);
    drawContactBlockSingleCol(ctx, card, pal, fontResolver, 80, contactStartY, h - contactStartY - 50, w - 160, "left");
  }
};

function renderCardContent(ctx, w, h, card, fontResolver) {
  const fn = S53_TEMPLATES[card.template_id];
  if (!fn) {
    throw new Error(`未知模板: ${card.template_id}`);
  }
  fn(ctx, w, h, card, card.palette, fontResolver);
}

function getCardDimensions(templateId) {
  if (templateId === S53_JA_VERTICAL_TEMPLATE) {
    return { w: 914, h: 1600 };
  }
  return { w: 1600, h: 914 };
}

function formatForGroundTruth(card) {
  return {
    id: card.id,
    set: card.set,
    features: card.features,
    image_filename: card.image_filename,
    lang: card.lang,
    template_id: card.template_id,
    distortion: card.distortion,
    origin: card.origin,
    expected: card.expected
  };
}

function formatForManifest(card) {
  return {
    id: card.id,
    lang: card.lang,
    set: card.set,
    template_id: card.template_id,
    features: card.features
  };
}

function computeSplitSummary(cards) {
  const bySet = {};
  const byLangSet = {};
  const byLangTemplate = {};
  const byLangFeature = {};
  for (const c of cards) {
    bySet[c.set] = (bySet[c.set] || 0) + 1;
    byLangSet[c.lang] = byLangSet[c.lang] || { tune: 0, val: 0, holdout: 0 };
    byLangSet[c.lang][c.set]++;

    byLangTemplate[c.lang] = byLangTemplate[c.lang] || {};
    byLangTemplate[c.lang][c.template_id] = (byLangTemplate[c.lang][c.template_id] || 0) + 1;

    byLangFeature[c.lang] = byLangFeature[c.lang] || {};
    for (const f of c.features) {
      byLangFeature[c.lang][f] = byLangFeature[c.lang][f] || { tune: 0, val: 0, holdout: 0, total: 0 };
      byLangFeature[c.lang][f][c.set]++;
      byLangFeature[c.lang][f].total++;
    }
  }
  return {
    seeds: S53_SEEDS,
    total: cards.length,
    bySet,
    byLangSet,
    byLangTemplate,
    byLangFeature
  };
}

const exported53 = {
  S53_SEEDS,
  S53_LANGS,
  S53_SETS,
  S53_SET_QUOTAS,
  S53_SEEN_TEMPLATES_COMMON,
  S53_UNSEEN_TEMPLATE,
  S53_JA_VERTICAL_TEMPLATE,
  S53_ALL_TEMPLATES,
  S53_ALL_FEATURES,
  S53_APPLICABLE_FEATURES,
  S53_ALLOWED_PHONE_PREFIXES,
  S53_PALETTES,
  S53_VOCAB,
  S53_TEMPLATES,
  createRng,
  build600Cases,
  renderCardContent,
  getCardDimensions,
  formatForGroundTruth,
  formatForManifest,
  computeSplitSummary
};

if (typeof module !== "undefined" && module.exports) {
  module.exports = exported53;
}
if (typeof window !== "undefined") {
  Object.assign(window, exported53);
}
