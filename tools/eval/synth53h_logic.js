// P53h 合成名片生成器纯逻辑模块（不依赖 canvas，可在 Node require 或 vm 沙盒运行）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53h.js tools/eval/output/s53h
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53h.js tools/eval/output/s53h

const S53_SEEDS = {
  h: 5321,
  shuffle: 5322
};

const S53_LANGS = ["ja", "en", "zh-CN", "zh-TW"];
const S53_SETS = ["h"];
const S53_SET_QUOTAS = { h: 150 }; // 每语言 150，合计 600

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

// 全新封存词库（与 s53、synthesizer_logic、legacy_cases 零交集，不分 shared/unseen）
const S53_VOCAB = {
  ja: {
    lastNames: [
      { t: "辻", r: "tsuji" }, { t: "牧野", r: "makino" }, { t: "北村", r: "kitamura" }, { t: "杉本", r: "sugimoto" },
      { t: "宮田", r: "miyata" }, { t: "吉村", r: "yoshimura" }, { t: "永井", r: "nagai" }, { t: "松尾", r: "matsuo" },
      { t: "荒木", r: "araki" }, { t: "須藤", r: "sudo" }, { t: "五十嵐", r: "igarashi" }, { t: "大石", r: "oishi" },
      { t: "河合", r: "kawai" }, { t: "田村", r: "tamura" }, { t: "野村", r: "nomura" }, { t: "浅野", r: "asano" },
      { t: "高田", r: "takada" }, { t: "岡本", r: "okamoto" }, { t: "松浦", r: "matsuura" }, { t: "中西", r: "nakanishi" },
      { t: "白石", r: "shiraishi" }, { t: "服部", r: "hattori" }, { t: "奥村", r: "okumura" }, { t: "川上", r: "kawakami" },
      { t: "早川", r: "hayakawa" }, { t: "栗原", r: "kurihara" }, { t: "星野", r: "hoshino" }, { t: "窪田", r: "kubota" },
      { t: "根岸", r: "negishi" }, { t: "塚本", r: "tsukamoto" }, { t: "落合", r: "ochiai" }, { t: "宇野", r: "uno" }
    ],
    firstNames: [
      { t: "雅人", r: "masato" }, { t: "浩二", r: "koji" }, { t: "信二", r: "shinji" }, { t: "和彦", r: "kazuhiko" },
      { t: "裕太", r: "yuta" }, { t: "智宏", r: "tomohiro" }, { t: "雄太", r: "yuta" }, { t: "文彦", r: "fumihiko" },
      { t: "光一", r: "koichi" }, { t: "孝志", r: "takashi" }, { t: "修一", r: "shuichi" }, { t: "賢治", r: "kenji" },
      { t: "仁", r: "hitoshi" }, { t: "稔", r: "minoru" }, { t: "由紀子", r: "yukiko" }, { t: "智子", r: "tomoko" },
      { t: "奈津美", r: "natsumi" }, { t: "亜希子", r: "akiko" }, { t: "晴美", r: "harumi" }, { t: "美智子", r: "michiko" },
      { t: "美奈子", r: "minako" }, { t: "千春", r: "chiharu" }, { t: "絵美", r: "emi" }, { t: "紗希", r: "saki" },
      { t: "明日香", r: "asuka" }, { t: "杏奈", r: "anna" }, { t: "桃子", r: "momoko" }, { t: "愛美", r: "manami" },
      { t: "奏太", r: "kanata" }, { t: "陽向", r: "hinata" }, { t: "伊織", r: "iori" }, { t: "楓", r: "kaede" }
    ],
    companies: [
      { base: "白峰ファーマ", suffix: "株式会社", prefixSuffix: false, en: "Shiramine Pharma Co., Ltd.", domain: "shiramine-ph.co.jp" },
      { base: "水戸精密工機", suffix: "株式会社", prefixSuffix: true, en: "Mito Precision Works Inc.", domain: "mito-pw.co.jp" },
      { base: "越後フードテック", suffix: "株式会社", prefixSuffix: false, en: "Echigo FoodTech Corp.", domain: "echigo-ft.co.jp" },
      { base: "尾張オートメーション", suffix: "株式会社", prefixSuffix: false, en: "Owari Automation Inc.", domain: "owari-auto.co.jp" },
      { base: "播磨ケミカルズ", suffix: "株式会社", prefixSuffix: true, en: "Harima Chemicals Co., Ltd.", domain: "harima-chem.co.jp" },
      { base: "薩摩ジオテック", suffix: "株式会社", prefixSuffix: false, en: "Satsuma GeoTech Corp.", domain: "satsuma-gt.co.jp" },
      { base: "陸奥パワーグリッド", suffix: "株式会社", prefixSuffix: false, en: "Mutsu PowerGrid Co., Ltd.", domain: "mutsu-pg.co.jp" },
      { base: "阿波メディカルラボ", suffix: "株式会社", prefixSuffix: true, en: "Awa Medical Lab Inc.", domain: "awa-ml.co.jp" },
      { base: "伊賀メカトロニクス", suffix: "株式会社", prefixSuffix: false, en: "Iga Mechatronics Co., Ltd.", domain: "iga-mecha.co.jp" },
      { base: "信越ポリマー技研", suffix: "合同会社", prefixSuffix: true, en: "Shinetsu Polymer Lab LLC", domain: "shinetsu-pl.co.jp" },
      { base: "讃岐造船鉄工", suffix: "株式会社", prefixSuffix: false, en: "Sanuki Shipbuilding Corp.", domain: "sanuki-sb.co.jp" },
      { base: "加賀オプティクス", suffix: "株式会社", prefixSuffix: false, en: "Kaga Optics Inc.", domain: "kaga-opt.co.jp" },
      { base: "駿河エアロパーツ", suffix: "株式会社", prefixSuffix: true, en: "Suruga AeroParts Corp.", domain: "suruga-ap.co.jp" },
      { base: "周防環境エンジニアリング", suffix: "株式会社", prefixSuffix: false, en: "Suo Eco Engineering Co., Ltd.", domain: "suo-eco.co.jp" },
      { base: "豊後データウェア", suffix: "株式会社", prefixSuffix: true, en: "Bungo Dataware Inc.", domain: "bungo-dw.co.jp" },
      { base: "能登水産流通", suffix: "株式会社", prefixSuffix: false, en: "Noto Marine Trade Corp.", domain: "noto-mt.co.jp" },
      { base: "美濃窯業マテリアル", suffix: "株式会社", prefixSuffix: false, en: "Mino Kiln Materials Co., Ltd.", domain: "mino-km.co.jp" },
      { base: "相模セミコンダクタ", suffix: "株式会社", prefixSuffix: true, en: "Sagami Semiconductor Inc.", domain: "sagami-sc.co.jp" },
      { base: "肥後アグリシステム", suffix: "株式会社", prefixSuffix: false, en: "Higo AgriSystem Corp.", domain: "higo-as.co.jp" },
      { base: "丹波木工クラフト", suffix: "株式会社", prefixSuffix: true, en: "Tamba Wood Craft Inc.", domain: "tamba-wc.co.jp" },
      { base: "土佐サイバーディフェンス", suffix: "合同会社", prefixSuffix: true, en: "Tosa Cyber Defense LLC", domain: "tosa-cd.co.jp" },
      { base: "但馬ファイバー工業", suffix: "株式会社", prefixSuffix: false, en: "Tajima Fiber Ind. Co., Ltd.", domain: "tajima-fi.co.jp" }
    ],
    deptModifiers: [
      "業務改革", "安全衛生", "資産運用", "設備保全", "資材購買", "市場調査",
      "広報渉外", "知的財産", "物流企画", "社内情報", "顧客対応", "設計開発"
    ],
    deptHeads: ["支社", "統括部", "営業所", "企画室", "分室", "プロジェクト", "ラボ"],
    titleModifiers: ["製造", "設計", "調達", "管理", "国際", "保全", "経理", "人事"],
    titleHeads: ["主幹", "参事", "副課長", "所長", "技師", "スペシャリスト", "コーディネーター", "エキスパート", "アドバイザー"],
    bilingualTitles: [
      "Design Lead", "Sales Executive", "Audit Manager", "Lab Director", "Field Supervisor",
      "Legal Counsel", "Branch Manager", "Brand Strategist", "Risk Advisor", "Account Executive"
    ],
    slogans: [
      "確かな技術で、暮らしの未来を支える。",
      "誠実な対話から、新たな価値を創造する。",
      "地域の産業とともに歩み続ける。",
      "現場の声に応え、社会に安心を届ける。",
      "Building Lasting Value Together.",
      "Precision Craft for Global Needs."
    ],
    addresses: [
      { line1: "〒108-0075 東京都港区港南2-16-1", line2: "品川イーストワンタワー19F", telPre: "03-", mobPre: "090-" },
      { line1: "〒101-0021 東京都千代田区外神田4-14-1", line2: "秋葉原UDXビル11F", telPre: "03-", mobPre: "080-" },
      { line1: "〒542-0081 大阪府大阪市中央区南船場4-4-21", line2: "りそな船場ビル8F", telPre: "06-", mobPre: "090-" },
      { line1: "〒461-0005 愛知県名古屋市東区東桜1-13-3", line2: "NHK名古屋放送センタービル17F", telPre: "052-", mobPre: "070-" },
      { line1: "〒231-0062 神奈川県横浜市中区桜木町1-1-7", line2: "ヒューリックみなとみらい10F", telPre: "045-", mobPre: "080-" },
      { line1: "〒060-0042 北海道札幌市中央区大通西3-6", line2: "北海道新聞社ビル9F", telPre: "011-", mobPre: "090-" },
      { line1: "〒812-0012 福岡県福岡市博多区博多駅中央街8-1", line2: "JRJP博多ビル12F", telPre: "092-", mobPre: "070-" },
      { line1: "〒135-0061 東京都江東区豊洲3-2-20", line2: "豊洲フロント14F", telPre: "03-", mobPre: "080-" },
      { line1: "〒532-0003 大阪府大阪市淀川区宮原3-5-36", line2: "新大阪トラストタワー15F", telPre: "06-", mobPre: "090-" }
    ]
  },
  en: {
    lastNames: [
      "Andrews", "Arnold", "Ball", "Barber", "Barton", "Bell", "Berry", "Black",
      "Bradley", "Burke", "Burns", "Carlson", "Carr", "Cox", "Cunningham", "Day",
      "Dixon", "Duncan", "Franklin", "Freeman", "Fuller", "Garrett", "Grant", "Gray",
      "Griffin", "Hamilton", "Hansen", "Harper", "Harrison", "Hart", "Hawkins", "Hayes"
    ],
    firstNames: [
      "Carl", "Charles", "Christopher", "Connor", "Edward", "Evan", "Felix", "Gabriel",
      "Gregory", "Ian", "Isaac", "Jacob", "Jeremy", "Jonathan", "Joseph", "Julian",
      "Alicia", "Beatrice", "Bridget", "Claudia", "Erica", "Georgia", "Helen", "Isabel",
      "Jessica", "Julia", "Karen", "Lauren", "Margaret", "Melanie", "Naomi", "Nicole"
    ],
    middleInitials: ["A.J.", "B.J.", "C.J.", "D.J.", "E.J.", "J.D.", "J.P.", "J.R.", "K.C.", "M.J.", "P.J.", "R.J.", "T.J."],
    companies: [
      { base: "Ashford Instruments", suffix: "Inc.", domain: "ashfordinst.com" },
      { base: "Birchwood Capital", suffix: "LLC", domain: "birchwoodcap.com" },
      { base: "Brookside Logistics", suffix: "Ltd.", domain: "brooksidelog.co.uk" },
      { base: "Chestnut BioLabs", suffix: "Inc.", domain: "chestnutbio.com" },
      { base: "Copperfield Systems", suffix: "Corp.", domain: "copperfieldsys.com" },
      { base: "Cresthill Advisory", suffix: "LLC", domain: "cresthilladv.com" },
      { base: "Eastgate Photonics", suffix: "Ltd.", domain: "eastgatephot.co.uk" },
      { base: "Fernwood Energy", suffix: "Group", domain: "fernwoodenergy.com" },
      { base: "Goldcrest Ventures", suffix: "Ltd.", domain: "goldcrestv.sg" },
      { base: "Greenfield Telecom", suffix: "Inc.", domain: "greenfieldtel.com" },
      { base: "Hawthorne Materials", suffix: "Corp.", domain: "hawthornemat.com" },
      { base: "Hillcrest Manufacturing", suffix: "Inc.", domain: "hillcrestmfg.com" },
      { base: "Lakeside Diagnostics", suffix: "Corp.", domain: "lakesidediag.com" },
      { base: "Meadowbrook Robotics", suffix: "Inc.", domain: "meadowbrookrobo.com" },
      { base: "Millstone Engineering", suffix: "Ltd.", domain: "millstoneeng.co.uk" },
      { base: "Northgate Maritime", suffix: "Ltd.", domain: "northgatemar.sg" },
      { base: "Parkview Security", suffix: "LLC", domain: "parkviewsec.com" },
      { base: "Ridgeway Software", suffix: "Inc.", domain: "ridgewaysw.com" },
      { base: "Silvercreek Cloud", suffix: "Inc.", domain: "silvercreekcloud.io" },
      { base: "Springdale Partners", suffix: "LLC", domain: "springdalepart.com" },
      { base: "Sunridge Aerospace", suffix: "Corp.", domain: "sunridgeaero.com" },
      { base: "Woodland Analytics", suffix: "Group", domain: "woodlandanalyt.com" }
    ],
    deptModifiers: [
      "Enterprise", "Domestic", "Research", "Manufacturing", "Logistics", "Procurement",
      "Compliance", "Security", "Quality", "Marketing", "Aviation", "Software"
    ],
    deptHeads: ["Office", "Center", "Team", "Bureau", "Practice", "Branch", "Desk"],
    titleModifiers: ["Account", "Sales", "Design", "Support", "Training", "Audit", "Testing", "Process"],
    titleHeads: ["Administrator", "Auditor", "Inspector", "Operator", "Representative", "Scientist", "Superintendent", "Trainer", "Counsel"],
    slogans: [
      "Engineering reliable systems for tomorrow.",
      "Precision insight across every operation.",
      "Built for global industrial performance.",
      "Delivering clarity in complex markets.",
      "Dependable solutions from lab to field.",
      "Advancing standards in modern enterprise."
    ],
    addresses: [
      { line1: "2100 Ross Avenue, Suite 1800", line2: "Dallas, TX 75201, USA", telPre: "+1 214 555 ", mobPre: "+1 214 630 " },
      { line1: "101 North First Avenue, Floor 15", line2: "Phoenix, AZ 85003, USA", telPre: "+1 602 555 ", mobPre: "+1 602 741 " },
      { line1: "600 B Street, Suite 2100", line2: "San Diego, CA 92101, USA", telPre: "+1 619 555 ", mobPre: "+1 619 820 " },
      { line1: "301 South Tryon Street, Suite 2600", line2: "Charlotte, NC 28202, USA", telPre: "+1 704 555 ", mobPre: "+1 704 912 " },
      { line1: "100 East Broad Street, Floor 14", line2: "Columbus, OH 43215, USA", telPre: "+1 614 555 ", mobPre: "+1 614 705 " },
      { line1: "1 St Peter's Square, Level 8", line2: "Manchester M2 3AE, United Kingdom", telPre: "+44 161 496 ", mobPre: "+44 7700 92" },
      { line1: "1055 West Georgia Street, Suite 1500", line2: "Vancouver, BC V6E 3P3, Canada", telPre: "+1 604 555 ", mobPre: "+1 604 718 " },
      { line1: "9 Straits View, #16-03 Marina One West Tower", line2: "Singapore 018937", telPre: "+65 6812 ", mobPre: "+65 9350 " },
      { line1: "333 Commerce Street, Suite 1700", line2: "Nashville, TN 37201, USA", telPre: "+1 615 555 ", mobPre: "+1 615 804 " }
    ]
  },
  "zh-CN": {
    lastNames: [
      { t: "诸葛", r: "zhuge" }, { t: "上官", r: "shangguan" }, { t: "慕容", r: "murong" }, { t: "公孙", r: "gongsun" },
      { t: "东方", r: "dongfang" }, { t: "令狐", r: "linghu" }, { t: "皇甫", r: "huangfu" }, { t: "宇文", r: "yuwen" },
      { t: "夏侯", r: "xiahou" }, { t: "端木", r: "duanmu" }, { t: "靳", r: "jin" }, { t: "晏", r: "yan" },
      { t: "屈", r: "qu" }, { t: "耿", r: "geng" }, { t: "邢", r: "xing" }, { t: "滕", r: "teng" },
      { t: "缪", r: "miao" }, { t: "嵇", r: "ji" }, { t: "舒", r: "shu" }, { t: "湛", r: "zhan" },
      { t: "臧", r: "zang" }, { t: "伏", r: "fu" }, { t: "季", r: "ji" }, { t: "祝", r: "zhu" },
      { t: "骆", r: "luo" }, { t: "纪", r: "ji" }, { t: "郁", r: "yu" }, { t: "项", r: "xiang" },
      { t: "席", r: "xi" }, { t: "童", r: "tong" }, { t: "颜", r: "yan" }, { t: "盛", r: "sheng" }
    ],
    firstNames: [
      { t: "宇宁", r: "yuning" }, { t: "景明", r: "jingming" }, { t: "子墨", r: "zimo" }, { t: "天泽", r: "tianze" },
      { t: "俊哲", r: "junzhe" }, { t: "修远", r: "xiuyuan" }, { t: "承志", r: "chengzhi" }, { t: "铭泽", r: "mingze" },
      { t: "德明", r: "deming" }, { t: "建平", r: "jianping" }, { t: "卫国", r: "weiguo" }, { t: "宏伟", r: "hongwei" },
      { t: "春生", r: "chunsheng" }, { t: "瑞霖", r: "ruilin" }, { t: "奕鸣", r: "yiming" }, { t: "星宇", r: "xingyu" },
      { t: "婉莹", r: "wanying" }, { t: "舒畅", r: "shuchang" }, { t: "语桐", r: "yutong" }, { t: "佳宁", r: "jianing" },
      { t: "雪莹", r: "xueying" }, { t: "思敏", r: "simin" }, { t: "雨薇", r: "yuwei" }, { t: "梓萱", r: "zixuan" },
      { t: "若琳", r: "ruolin" }, { t: "慧琳", r: "huilin" }, { t: "晓燕", r: "xiaoyan" }, { t: "春梅", r: "chunmei" },
      { t: "烁", r: "shuo" }, { t: "峻", r: "jun" }, { t: "霖", r: "lin" }, { t: "萱", r: "xuan" }
    ],
    enFirstNames: [
      "Barry", "Bernard", "Dominic", "Edgar", "Francis", "Gerald", "Malcolm",
      "Barbara", "Beverly", "Donna", "Marilyn", "Patricia", "Sandra", "Teresa"
    ],
    companies: [
      { base: "华晟精密测控", suffix: "有限公司", en: "Huasheng Precision Test Ltd.", domain: "hs-test.cn" },
      { base: "中联数科云平台", suffix: "股份有限公司", en: "Zhonglian Cloud Tech Corp.", domain: "zl-cloud.cn" },
      { base: "长虹新材研发", suffix: "有限公司", en: "Changhong NewMat Lab Ltd.", domain: "ch-newmat.cn" },
      { base: "北极航运物流", suffix: "有限公司", en: "Beiji Shipping Logistics Ltd.", domain: "bj-shipping.cn" },
      { base: "天衡工业传感", suffix: "股份有限公司", en: "Tianheng Industrial Sense Corp.", domain: "th-sense.cn" },
      { base: "博瑞智能装备", suffix: "有限公司", en: "Borui Smart Gear Ltd.", domain: "br-gear.cn" },
      { base: "康宁生物制药", suffix: "股份有限公司", en: "Kangning BioPharma Corp.", domain: "kn-biopharma.cn" },
      { base: "北斗空间信息", suffix: "有限公司", en: "Beidou Spatial Info Ltd.", domain: "bd-spatial.cn" },
      { base: "绿洲水务环保", suffix: "有限公司", en: "Oasis Water Eco Ltd.", domain: "oasis-eco.cn" },
      { base: "顺达冷链仓储", suffix: "有限公司", en: "Shunda ColdChain Ltd.", domain: "sd-coldchain.cn" },
      { base: "筑梦数字建筑", suffix: "有限公司", en: "Zhumeng Digital Arch Ltd.", domain: "zm-arch.cn" },
      { base: "锐捷网络通讯", suffix: "股份有限公司", en: "Ruijie NetComm Corp.", domain: "rj-netcomm.cn" },
      { base: "仁和康复医疗", suffix: "有限公司", en: "Renhe Rehab Med Ltd.", domain: "rh-rehab.cn" },
      { base: "沃野现代农业", suffix: "股份有限公司", en: "Woye Modern Agri Corp.", domain: "wy-agri.cn" },
      { base: "智控机电系统", suffix: "有限公司", en: "Zhikong Mechatronic Ltd.", domain: "zk-mecha.cn" },
      { base: "金盾资产评估", suffix: "有限公司", en: "Jindun Asset Eval Ltd.", domain: "jd-eval.cn" },
      { base: "碧波海洋工程", suffix: "有限公司", en: "Bibo Ocean Eng Ltd.", domain: "bb-ocean.cn" },
      { base: "耀华光学镀膜", suffix: "股份有限公司", en: "Yaohua Optical Coating Corp.", domain: "yh-optics.cn" },
      { base: "恒基低碳建筑", suffix: "有限公司", en: "Hengji LowCarbon Build Ltd.", domain: "hj-lowcarbon.cn" },
      { base: "凌空无人系统", suffix: "有限公司", en: "Lingkong Unmanned Sys Ltd.", domain: "lk-unmanned.cn" },
      { base: "磐石信息安全", suffix: "有限公司", en: "Panshi InfoSec Ltd.", domain: "ps-infosec.cn" },
      { base: "聚力电网储能", suffix: "股份有限公司", en: "Juli Grid Storage Corp.", domain: "jl-storage.cn" }
    ],
    deptModifiers: [
      "采购物流", "法务审计", "生产制造", "西南大区", "华南大区", "安全环保",
      "信息安全", "技术研发", "市场推广", "设备维护", "售后服务", "行政总务"
    ],
    deptHeads: ["所", "组", "专班", "工作站", "实验室", "服务处", "运营部"],
    titleModifiers: ["销售", "财务", "法务", "人事", "生产", "采购", "物流", "安全"],
    titleHeads: ["总管", "专责", "技术员", "副总", "督导", "规划师", "调度", "技师", "秘书"],
    bilingualTitles: [
      "Supply Chain Head", "Legal Director", "Safety Manager", "Logistics Lead", "Plant Director",
      "Purchasing Head", "Finance Analyst", "Production Lead", "Compliance Head"
    ],
    slogans: [
      "稳健经营，服务产业一线。",
      "技术立企，携手伙伴同行。",
      "精准制造，助力产业革新。",
      "诚实守信，追求卓越品质。",
      "Crafted for Industrial Reliability.",
      "Advancing Smart Manufacturing."
    ],
    addresses: [
      { line1: "北京市丰台区丽泽路18号", line2: "丽泽SOHO南塔14层", telPre: "010-", mobPre: "+86 130 " },
      { line1: "上海市长宁区仙霞路99号", line2: "尚嘉中心17楼", telPre: "021-", mobPre: "+86 133 " },
      { line1: "广东省深圳市宝安区新湖路99号", line2: "壹方中心A座21层", telPre: "0755-", mobPre: "+86 134 " },
      { line1: "浙江省杭州市上城区解放东路29号", line2: "迪凯银座12层", telPre: "0571-", mobPre: "+86 156 " },
      { line1: "四川省成都市武侯区人民南路四段3号", line2: "来福士广场T1栋15层", telPre: "028-", mobPre: "+86 157 " },
      { line1: "广东省广州市海珠区阅江西路366号", line2: "广报中心南塔19楼", telPre: "020-", mobPre: "+86 177 " },
      { line1: "江苏省南京市玄武区中山路18号", line2: "德基广场二期写字楼24层", telPre: "025-", mobPre: "+86 180 " },
      { line1: "北京市石景山区石景山路20号", line2: "中铁建设大厦8层", telPre: "010-", mobPre: "+86 181 " },
      { line1: "上海市杨浦区淞沪路388号", line2: "创智天地7号楼10层", telPre: "021-", mobPre: "+86 182 " }
    ]
  },
  "zh-TW": {
    lastNames: [
      { t: "長孫", r: "changsun" }, { t: "百里", r: "paili" }, { t: "呼延", r: "huyen" }, { t: "尉遲", r: "yuchih" },
      { t: "鍾離", r: "chungli" }, { t: "申屠", r: "shentu" }, { t: "聞人", r: "wenjen" }, { t: "太史", r: "taishih" },
      { t: "鮮于", r: "hsienyu" }, { t: "公羊", r: "kungyang" }, { t: "塗", r: "tu" }, { t: "阮", r: "juan" },
      { t: "連", r: "lien" }, { t: "凌", r: "ling" }, { t: "倪", r: "ni" }, { t: "卓", r: "cho" },
      { t: "官", r: "kuan" }, { t: "巫", r: "wu" }, { t: "房", r: "fang" }, { t: "樊", r: "fan" },
      { t: "查", r: "cha" }, { t: "柏", r: "po" }, { t: "桂", r: "kuei" }, { t: "桑", r: "sang" },
      { t: "梅", r: "mei" }, { t: "符", r: "fu" }, { t: "莫", r: "mo" }, { t: "區", r: "ou" },
      { t: "麥", r: "mai" }, { t: "焦", r: "chiao" }, { t: "華", r: "hua" }, { t: "裘", r: "chiu" }
    ],
    firstNames: [
      { t: "冠霖", r: "kuanlin" }, { t: "庭瑋", r: "tingwei" }, { t: "承翰", r: "chenghan" }, { t: "柏勳", r: "pohsun" },
      { t: "奕廷", r: "iting" }, { t: "秉諺", r: "pingyen" }, { t: "宇哲", r: "yuche" }, { t: "俊廷", r: "chunting" },
      { t: "家齊", r: "chiachi" }, { t: "建良", r: "chienliang" }, { t: "志銘", r: "chihming" }, { t: "文傑", r: "wenchieh" },
      { t: "俊宏", r: "chunhung" }, { t: "慶豐", r: "chingfeng" }, { t: "瑞祥", r: "juihsiang" }, { t: "啟銘", r: "chiming" },
      { t: "靜雯", r: "chingwen" }, { t: "雅筑", r: "yachu" }, { t: "佳慧", r: "chiahui" }, { t: "怡靜", r: "iching" },
      { t: "惠如", r: "huiju" }, { t: "淑惠", r: "shuhui" }, { t: "佩芬", r: "peifen" }, { t: "若芸", r: "joyun" },
      { t: "姿穎", r: "tzuying" }, { t: "詠琪", r: "yungchi" }, { t: "品潔", r: "pinchieh" }, { t: "亭儀", r: "tingyi" },
      { t: "韻如", r: "yunju" }, { t: "映彤", r: "yingtung" }, { t: "欣樺", r: "hsinhua" }, { t: "凱婷", r: "kaiting" }
    ],
    enFirstNames: [
      "Anthony", "Clifford", "Harvey", "Leonard", "Marshall", "Philip", "Timothy",
      "Alison", "Carolyn", "Christine", "Irene", "Jennifer", "Nancy", "Valerie"
    ],
    companies: [
      { base: "新竹矽晶微測", suffix: "股份有限公司", en: "Hsinchu Silicon Test Corp.", domain: "hc-sitest.com.tw" },
      { base: "高雄港埠物流", suffix: "股份有限公司", en: "Kaohsiung Port Logistics Inc.", domain: "kh-portlog.com.tw" },
      { base: "苗栗精密齒輪", suffix: "股份有限公司", en: "Miaoli Precision Gear Corp.", domain: "ml-gear.com.tw" },
      { base: "彰化紡織科技", suffix: "股份有限公司", en: "Changhua Textile Tech Inc.", domain: "ch-tex.com.tw" },
      { base: "宜蘭生技農產", suffix: "有限公司", en: "Yilan BioAgri Ltd.", domain: "yl-bioagri.com.tw" },
      { base: "屏東水產冷鏈", suffix: "股份有限公司", en: "Pingtung Marine Chain Corp.", domain: "pt-marine.com.tw" },
      { base: "基隆海事電機", suffix: "股份有限公司", en: "Keelung Marine Electric Inc.", domain: "kl-electric.com.tw" },
      { base: "台南光電材料", suffix: "股份有限公司", en: "Tainan OptoMaterials Corp.", domain: "tn-opto.com.tw" },
      { base: "雲林智慧機械", suffix: "股份有限公司", en: "Yunlin Smart Machinery Inc.", domain: "yl-mach.com.tw" },
      { base: "南投茶業文創", suffix: "有限公司", en: "Nantou Tea Craft Ltd.", domain: "nt-craft.com.tw" },
      { base: "澎湖海風能源", suffix: "股份有限公司", en: "Penghu Offshore Wind Corp.", domain: "ph-wind.com.tw" },
      { base: "台東自然生醫", suffix: "有限公司", en: "Taitung NatureBio Ltd.", domain: "tt-naturebio.com.tw" },
      { base: "觀塘工業儀表", suffix: "有限公司", en: "KwunTong Industrial Meter Ltd.", domain: "kt-meter.com.hk" },
      { base: "葵涌冷凍倉儲", suffix: "有限公司", en: "KwaiChung Cold Storage Ltd.", domain: "kc-storage.com.hk" },
      { base: "北角金融顧問", suffix: "有限公司", en: "NorthPoint Financial Adv Ltd.", domain: "np-finadv.com.hk" },
      { base: "太古城數碼影像", suffix: "有限公司", en: "Taikoo Digital Imaging Ltd.", domain: "tk-imaging.com.hk" },
      { base: "紅磡建築結構", suffix: "有限公司", en: "HungHom Structural Eng Ltd.", domain: "hh-struct.com.hk" },
      { base: "大埔環保科技", suffix: "有限公司", en: "TaiPo EcoTech Solutions Ltd.", domain: "tp-ecotech.com.hk" },
      { base: "元朗現代食品", suffix: "有限公司", en: "YuenLong Modern Foods Ltd.", domain: "yl-foods.com.hk" },
      { base: "將軍澳雲端數據", suffix: "有限公司", en: "TKO Cloud Data Ltd.", domain: "tko-cloud.com.hk" },
      { base: "西環海運代理", suffix: "有限公司", en: "SaiWan Shipping Agency Ltd.", domain: "sw-shipping.com.hk" },
      { base: "上環企業秘書", suffix: "有限公司", en: "SheungWan Corp Services Ltd.", domain: "sw-corp.com.hk" }
    ],
    deptModifiers: [
      "生產製造", "品管檢驗", "售後服務", "廠務工安", "媒體公關", "投資關係",
      "通路發展", "資訊系統", "倉儲物流", "成本會計", "法務稽核", "客戶服務"
    ],
    deptHeads: ["辦事處", "規劃處", "小組", "分處", "營運處", "工作室", "實驗室"],
    titleModifiers: ["通路", "製造", "採購", "品保", "人資", "工安", "物流", "資安"],
    titleHeads: ["襄理", "股長", "廠長", "檢驗師", "督導", "秘書", "處長", "設計師", "稽核員"],
    bilingualTitles: [
      "Quality Auditor", "Logistics Manager", "Procurement Lead", "Factory Supervisor",
      "Account Manager", "Compliance Officer", "Design Specialist", "Service Director", "Treasury Analyst"
    ],
    slogans: [
      "專注品質工藝，創造長期價值。",
      "以誠待人，穩健拓展亞太業務。",
      "連結在地產業與國際市場。",
      "務實創新，守護每一項承諾。",
      "Trusted Quality for Modern Industry.",
      "Precision Engineering Across Asia."
    ],
    addresses: [
      { line1: "台北市信義區松仁路89號", line2: "交易廣場二號9樓", telPre: "+886 2 ", mobPre: "+886 912 " },
      { line1: "台北市中山區南京東路三段168號", line2: "鼎廬金融大樓14樓", telPre: "+886 2 ", mobPre: "+886 919 " },
      { line1: "桃園市桃園區中正路1080號", line2: "藝文商辦大樓11樓", telPre: "+886 3 ", mobPre: "+886 921 " },
      { line1: "台中市西屯區市政北二路238號", line2: "鼎盛BHW大樓16樓", telPre: "+886 4 ", mobPre: "+886 935 " },
      { line1: "高雄市左營區博愛二路366號", line2: "王象世貿大樓8樓", telPre: "+886 7 ", mobPre: "+886 958 " },
      { line1: "香港九龍尖沙咀廣東道25號", line2: "港威大廈一座18樓1802室", telPre: "+852 ", mobPre: "+852 9210 " },
      { line1: "香港港島太古城英皇道1111號", line2: "太古城中心一期12樓1206室", telPre: "+852 ", mobPre: "+852 6412 " },
      { line1: "新北市中和區建八路2號", line2: "遠東世紀廣場C棟10樓", telPre: "+886 2 ", mobPre: "+886 968 " },
      { line1: "新竹市北區北大路307號", line2: "經國商務中心6樓", telPre: "+886 3 ", mobPre: "+886 975 " }
    ]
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

function buildDepartment(rng, lang) {
  const v = S53_VOCAB[lang];
  const mod = pickFrom(rng, v.deptModifiers);
  const head = pickFrom(rng, v.deptHeads);
  const text = lang === "en" ? `${mod} ${head}` : `${mod}${head}`;
  return { text, mod, head };
}

function buildSingleTitle(rng, lang, excludeText) {
  const v = S53_VOCAB[lang];
  for (let tries = 0; tries < 20; tries++) {
    const mod = pickFrom(rng, v.titleModifiers);
    const head = pickFrom(rng, v.titleHeads);
    const text = lang === "en" ? `${mod} ${head}` : `${mod}${head}`;
    if (text !== excludeText) {
      return { text, mod, head };
    }
  }
  const fallbackMod = v.titleModifiers[0];
  const fallbackHead = v.titleHeads[0];
  return {
    text: lang === "en" ? `${fallbackMod} ${fallbackHead}` : `${fallbackMod}${fallbackHead}`,
    mod: fallbackMod,
    head: fallbackHead
  };
}

function assignBucketTemplates(rng, lang, count) {
  const pool = lang === "ja"
    ? [...S53_SEEN_TEMPLATES_COMMON, S53_UNSEEN_TEMPLATE, S53_JA_VERTICAL_TEMPLATE]
    : [...S53_SEEN_TEMPLATES_COMMON, S53_UNSEEN_TEMPLATE];
  const templates = [];
  for (let i = 0; i < count; i++) {
    templates.push(pool[i % pool.length]);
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

function assignBucketFeatures(rng, lang, count) {
  const applicable = S53_APPLICABLE_FEATURES[lang];
  const minCount = 14;
  const featureSets = Array.from({ length: count }, () => []);

  // 第一步：保证每个适用特征达到下限（每语言每个适用特征 >= 14）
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
      throw new Error(`特征下限无法满足: h/${lang}/${feat}`);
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
  const splitList = [];

  for (const lang of S53_LANGS) {
    const count = S53_SET_QUOTAS[setName];
    const templates = assignBucketTemplates(rng, lang, count);
    const featAssignments = assignBucketFeatures(rng, lang, count);
    const v = S53_VOCAB[lang];

    for (let i = 0; i < count; i++) {
      const template_id = templates[i];
      const features = featAssignments[i];
      const pal = S53_PALETTES[Math.floor(rng() * S53_PALETTES.length)];

      // 姓名与公司选择（确保与基础公司名组合全局唯一）
      let lnObj, fnObj, coObj, fullNameStr, lastName, firstName, middleInitial = "", emailUser = "";
      let coDisplay = "";
      let enNameStr = "";

      for (let attempt = 0; attempt < 200; attempt++) {
        lnObj = pickFrom(rng, v.lastNames);
        fnObj = pickFrom(rng, v.firstNames);
        coObj = pickFrom(rng, v.companies);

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
            const enFn = pickFrom(rng, v.enFirstNames);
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
        deptMeta = buildDepartment(rng, lang);
        deptStr = deptMeta.text;
      }

      const ti1 = buildSingleTitle(rng, lang, "");
      let ti2 = null;
      if (features.includes("multi_title")) {
        ti2 = buildSingleTitle(rng, lang, ti1.text);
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
          bilingualTitle = pickFrom(rng, v.bilingualTitles);
        } else {
          bilingualCo = coObj.en;
          if (!bilingualName) bilingualName = enNameStr;
        }
      }

      // 口号（装饰文本，不进 expected）
      let sloganStr = "";
      if (rng() < 0.35) {
        sloganStr = pickFrom(rng, v.slogans);
      }

      // 地址
      const addrObj = pickFrom(rng, v.addresses);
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
        origin: "s53h",
        expected,
        render,
        _meta: {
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
  const hCases = buildSplitCases("h", S53_SEEDS.h, usedPairs);

  const shuffleRng = createRng(S53_SEEDS.shuffle);
  const shuffled = shuffleWithRng(shuffleRng, hCases);

  return shuffled.map((item, idx) => {
    const id = "s53h_" + String(idx + 1).padStart(4, "0");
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
    // 双角斜切几何装饰 + 内框 + 底栏（s53h 中全库照常参与轮转）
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
    byLangSet[c.lang] = byLangSet[c.lang] || { h: 0 };
    byLangSet[c.lang][c.set]++;

    byLangTemplate[c.lang] = byLangTemplate[c.lang] || {};
    byLangTemplate[c.lang][c.template_id] = (byLangTemplate[c.lang][c.template_id] || 0) + 1;

    byLangFeature[c.lang] = byLangFeature[c.lang] || {};
    for (const f of c.features) {
      byLangFeature[c.lang][f] = byLangFeature[c.lang][f] || { h: 0, total: 0 };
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
