// P53g 合成名片生成器纯逻辑模块（不依赖 canvas，可在 Node require 或 vm 沙盒运行）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53g.js tools/eval/output/s53g
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53g.js tools/eval/output/s53g

const S53_SEEDS = {
  g: 5311,
  shuffle: 5312
};

const S53_LANGS = ["ja", "en", "zh-CN", "zh-TW"];
const S53_SETS = ["g"];
const S53_SET_QUOTAS = { g: 150 }; // 每语言 150，合计 600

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
      { t: "上田", r: "ueda" }, { t: "金子", r: "kaneko" }, { t: "三浦", r: "miura" }, { t: "丸山", r: "maruyama" },
      { t: "小島", r: "kojima" }, { t: "工藤", r: "kudo" }, { t: "松井", r: "matsui" }, { t: "久保", r: "kubo" },
      { t: "佐野", r: "sano" }, { t: "酒井", r: "sakai" }, { t: "森田", r: "morita" }, { t: "安藤", r: "ando" },
      { t: "新井", r: "arai" }, { t: "古川", r: "furukawa" }, { t: "島田", r: "shimada" }, { t: "菅原", r: "sugawara" },
      { t: "岩崎", r: "iwasaki" }, { t: "高木", r: "takagi" }, { t: "木下", r: "kinoshita" }, { t: "中山", r: "nakayama" },
      { t: "大西", r: "onishi" }, { t: "川口", r: "kawaguchi" }, { t: "宮本", r: "miyamoto" }, { t: "市川", r: "ichikawa" },
      { t: "本田", r: "honda" }, { t: "飯田", r: "iida" }, { t: "堀", r: "hori" }, { t: "望月", r: "mochizuki" },
      { t: "小山", r: "koyama" }, { t: "片山", r: "katayama" }, { t: "関口", r: "sekiguchi" }, { t: "鶴田", r: "tsuruta" }
    ],
    firstNames: [
      { t: "博之", r: "hiroyuki" }, { t: "伸一", r: "shinichi" }, { t: "正樹", r: "masaki" }, { t: "健司", r: "kenji" },
      { t: "克己", r: "katsumi" }, { t: "貴之", r: "takayuki" }, { t: "洋平", r: "yohei" }, { t: "陽介", r: "yosuke" },
      { t: "幸一", r: "koichi" }, { t: "充", r: "mitsuru" }, { t: "弘樹", r: "hiroki" }, { t: "武史", r: "takeshi" },
      { t: "英明", r: "hideaki" }, { t: "典子", r: "noriko" }, { t: "直美", r: "naomi" }, { t: "久美子", r: "kumiko" },
      { t: "明美", r: "akemi" }, { t: "順子", r: "junko" }, { t: "陽子", r: "yoko" }, { t: "京子", r: "kyoko" },
      { t: "和美", r: "kazumi" }, { t: "真美", r: "mami" }, { t: "早紀", r: "saki" }, { t: "春菜", r: "haruna" },
      { t: "詩織", r: "shiori" }, { t: "彩乃", r: "ayano" }, { t: "菜々子", r: "nanako" }, { t: "悠斗", r: "yuto" },
      { t: "海斗", r: "kaito" }, { t: "蒼真", r: "soma" }, { t: "湊", r: "minato" }, { t: "律", r: "ritsu" }
    ],
    companies: [
      { base: "暁インダストリーズ", suffix: "株式会社", prefixSuffix: false, en: "Akatsuki Industries Co., Ltd.", domain: "akatsuki-ind.co.jp" },
      { base: "碧海ロジスティクス", suffix: "株式会社", prefixSuffix: true, en: "Aoumi Logistics Inc.", domain: "aoumi-log.co.jp" },
      { base: "清流エレクトロン", suffix: "株式会社", prefixSuffix: false, en: "Seiryu Electron Corp.", domain: "seiryu-el.co.jp" },
      { base: "千歳マテリアルズ", suffix: "株式会社", prefixSuffix: false, en: "Chitose Materials Inc.", domain: "chitose-mat.co.jp" },
      { base: "信濃ソリューション", suffix: "株式会社", prefixSuffix: true, en: "Shinano Solution Co., Ltd.", domain: "shinano-sol.co.jp" },
      { base: "朝霧バイオテック", suffix: "株式会社", prefixSuffix: false, en: "Asagiri Biotech Corp.", domain: "asagiri-bt.co.jp" },
      { base: "黒潮海洋開発", suffix: "株式会社", prefixSuffix: false, en: "Kuroshio Marine Dev Co., Ltd.", domain: "kuroshio-md.co.jp" },
      { base: "橘製薬工業", suffix: "株式会社", prefixSuffix: true, en: "Tachibana Pharma Inc.", domain: "tachibana-ph.co.jp" },
      { base: "飛騨木工製作所", suffix: "株式会社", prefixSuffix: false, en: "Hida Woodcraft Co., Ltd.", domain: "hida-wc.co.jp" },
      { base: "伊予デジタルワークス", suffix: "合同会社", prefixSuffix: true, en: "Iyo Digital Works LLC", domain: "iyo-dw.co.jp" },
      { base: "甲斐重機工業", suffix: "株式会社", prefixSuffix: false, en: "Kai Heavy Machinery Corp.", domain: "kai-hm.co.jp" },
      { base: "瀬戸内エネルギー", suffix: "株式会社", prefixSuffix: false, en: "Setouchi Energy Inc.", domain: "setouchi-en.co.jp" },
      { base: "若葉アグリテック", suffix: "株式会社", prefixSuffix: true, en: "Wakaba AgriTech Corp.", domain: "wakaba-at.co.jp" },
      { base: "北斗計測機器", suffix: "株式会社", prefixSuffix: false, en: "Hokuto Instruments Co., Ltd.", domain: "hokuto-ins.co.jp" },
      { base: "彩雲クラウドサービス", suffix: "株式会社", prefixSuffix: true, en: "Saiun Cloud Service Inc.", domain: "saiun-cs.co.jp" },
      { base: "玄海水産加工", suffix: "株式会社", prefixSuffix: false, en: "Genkai Marine Foods Corp.", domain: "genkai-mf.co.jp" },
      { base: "出雲セラミックス", suffix: "株式会社", prefixSuffix: false, en: "Izumo Ceramics Co., Ltd.", domain: "izumo-cer.co.jp" },
      { base: "筑波フォトニクス", suffix: "株式会社", prefixSuffix: true, en: "Tsukuba Photonics Inc.", domain: "tsukuba-ph.co.jp" },
      { base: "有明情報システム", suffix: "株式会社", prefixSuffix: false, en: "Ariake Info Systems Corp.", domain: "ariake-is.co.jp" },
      { base: "吉野都市建築", suffix: "株式会社", prefixSuffix: true, en: "Yoshino Urban Arch Inc.", domain: "yoshino-ua.co.jp" },
      { base: "天城セキュリティ", suffix: "合同会社", prefixSuffix: true, en: "Amagi Security LLC", domain: "amagi-sec.co.jp" },
      { base: "紀伊繊維工業", suffix: "株式会社", prefixSuffix: false, en: "Kii Textile Industries Co., Ltd.", domain: "kii-tex.co.jp" }
    ],
    deptModifiers: [
      "新規事業", "品質管理", "技術統括", "経営戦略", "調達物流", "広報宣伝",
      "人材育成", "法務知財", "経理監査", "生産技術", "海外販売", "情報基盤"
    ],
    deptHeads: ["本部", "事業部", "局", "チーム", "部門", "ユニット", "オフィス"],
    titleModifiers: ["企画", "技術", "法人", "品質", "製品", "研究", "情報", "業務"],
    titleHeads: ["次長", "係長", "本部長", "主査", "プロデューサー", "プランナー", "コンサルタント", "アーキテクト", "アナリスト"],
    bilingualTitles: [
      "Deputy Director", "Assistant Manager", "System Architect", "Business Analyst", "Project Coordinator",
      "Technical Specialist", "Senior Producer", "Operations Head", "Client Partner", "Group Leader"
    ],
    slogans: [
      "挑戦と共創で、産業の明日を拓く。",
      "現場の知恵を、社会の力へ。",
      "ものづくりの原点から未来を創る。",
      "地域と世界を結ぶパートナー。",
      "Crafting Reliability Every Day.",
      "Progress Through Precision."
    ],
    addresses: [
      { line1: "〒105-6021 東京都港区虎ノ門4-3-1", line2: "城山トラストタワー21F", telPre: "03-", mobPre: "090-" },
      { line1: "〒141-0032 東京都品川区大崎1-11-2", line2: "ゲートシティ大崎イーストタワー10F", telPre: "03-", mobPre: "080-" },
      { line1: "〒530-0011 大阪府大阪市北区大深町3-1", line2: "グランフロント大阪北館13F", telPre: "06-", mobPre: "090-" },
      { line1: "〒453-6120 愛知県名古屋市中村区平池町4-60-12", line2: "グローバルゲート20F", telPre: "052-", mobPre: "070-" },
      { line1: "〒222-0033 神奈川県横浜市港北区新横浜2-5-15", line2: "日総第22ビル7F", telPre: "045-", mobPre: "080-" },
      { line1: "〒060-0002 北海道札幌市中央区北2条西4-1", line2: "札幌三井JPビルディング14F", telPre: "011-", mobPre: "090-" },
      { line1: "〒812-0013 福岡県福岡市博多区博多駅東2-5-19", line2: "サンライフ第3ビル6F", telPre: "092-", mobPre: "070-" },
      { line1: "〒163-0425 東京都新宿区西新宿2-1-1", line2: "新宿三井ビルディング25F", telPre: "03-", mobPre: "080-" },
      { line1: "〒550-0005 大阪府大阪市西区西本町1-4-1", line2: "オリックス本町ビル18F", telPre: "06-", mobPre: "090-" }
    ]
  },
  en: {
    lastNames: [
      "Abbott", "Armstrong", "Bailey", "Baker", "Baldwin", "Barnes", "Barrett", "Bates",
      "Bishop", "Bryant", "Burton", "Butler", "Caldwell", "Carroll", "Chambers", "Chandler",
      "Clayton", "Collins", "Crawford", "Curtis", "Daniels", "Dean", "Douglas", "Dunn",
      "Elliott", "Ellis", "Fisher", "Fleming", "Ford", "Fox", "Gardner", "Gibson"
    ],
    firstNames: [
      "Aaron", "Adam", "Adrian", "Alan", "Albert", "Alec", "Blake", "Brandon",
      "Brent", "Bruce", "Colin", "Craig", "Abigail", "Amber", "Bethany", "Brenda",
      "Brooke", "Camille", "Caroline", "Catherine", "Daphne", "Denise", "Diana", "Eleanor",
      "Elena", "Elizabeth", "Erin", "Evelyn", "Faith", "Fiona", "Gemma", "Heather"
    ],
    middleInitials: ["F.", "G.", "H.", "I.", "N.", "O.", "P.", "Q.", "U.", "V.", "X.", "Y.", "Z."],
    companies: [
      { base: "Alderbrook Systems", suffix: "Inc.", domain: "alderbrooksys.com" },
      { base: "Bayside Instruments", suffix: "Corp.", domain: "baysideinst.com" },
      { base: "Cedarpoint Capital", suffix: "LLC", domain: "cedarpointcap.com" },
      { base: "Driftwood Logistics", suffix: "Ltd.", domain: "driftwoodlog.co.uk" },
      { base: "Elmwood Diagnostics", suffix: "Inc.", domain: "elmwooddiag.com" },
      { base: "Fairview Robotics", suffix: "Corp.", domain: "fairviewrobo.com" },
      { base: "Glenwood Energy", suffix: "Group", domain: "glenwoodenergy.com" },
      { base: "Highland Photonics", suffix: "Ltd.", domain: "highlandphotonics.co.uk" },
      { base: "Ironbridge Partners", suffix: "LLC", domain: "ironbridgepart.com" },
      { base: "Juniper Cloud", suffix: "Inc.", domain: "junipercloud.io" },
      { base: "Kingsway Maritime", suffix: "Ltd.", domain: "kingswaymar.sg" },
      { base: "Linden Materials", suffix: "Corp.", domain: "lindenmat.com" },
      { base: "Maplewood Advisory", suffix: "LLC", domain: "maplewoodadv.com" },
      { base: "Newhaven Telecom", suffix: "Inc.", domain: "newhaventel.com" },
      { base: "Oakhaven BioLabs", suffix: "Ltd.", domain: "oakhavenbio.co.uk" },
      { base: "Pinecrest Manufacturing", suffix: "Corp.", domain: "pinecrestmfg.com" },
      { base: "Quarryline Engineering", suffix: "Inc.", domain: "quarrylineeng.com" },
      { base: "Riverbend Security", suffix: "LLC", domain: "riverbendsec.com" },
      { base: "Stonebridge Ventures", suffix: "Ltd.", domain: "stonebridgev.sg" },
      { base: "Timberline Software", suffix: "Inc.", domain: "timberlinesw.com" },
      { base: "Upland Aerospace", suffix: "Corp.", domain: "uplandaero.com" },
      { base: "Windmill Analytics", suffix: "Group", domain: "windmillanalyt.com" }
    ],
    deptModifiers: [
      "Business", "Technical", "Field", "Platform", "Data", "Network",
      "Retail", "Industrial", "Partner", "Risk", "Clinical", "Hardware"
    ],
    deptHeads: ["Department", "Group", "Unit", "Services", "Solutions", "Systems", "Management"],
    titleModifiers: ["Lead", "Chief", "Principal", "Staff", "Managing", "National", "Junior", "Acting"],
    titleHeads: ["Analyst", "Architect", "Coordinator", "Supervisor", "Planner", "Technician", "Strategist", "Developer", "Controller"],
    slogans: [
      "Connecting teams through dependable technology.",
      "Clarity and craft in every solution.",
      "Designed for modern enterprise workflows.",
      "Advancing reliability across global markets.",
      "Driven by insight, built to last.",
      "Empowering partners worldwide."
    ],
    addresses: [
      { line1: "1801 California Street, Suite 3900", line2: "Denver, CO 80202, USA", telPre: "+1 303 555 ", mobPre: "+1 303 614 " },
      { line1: "191 Peachtree Street NE, Floor 24", line2: "Atlanta, GA 30303, USA", telPre: "+1 404 555 ", mobPre: "+1 404 721 " },
      { line1: "1700 Market Street, Suite 2800", line2: "Philadelphia, PA 19103, USA", telPre: "+1 215 555 ", mobPre: "+1 215 802 " },
      { line1: "777 Main Street, Suite 1400", line2: "Fort Worth, TX 76102, USA", telPre: "+1 817 555 ", mobPre: "+1 817 912 " },
      { line1: "25 Cabot Square, Level 11", line2: "London E14 4QZ, United Kingdom", telPre: "+44 20 7901 ", mobPre: "+44 7700 91" },
      { line1: "100 King Street West, Suite 5600", line2: "Toronto, ON M5X 1C9, Canada", telPre: "+1 416 555 ", mobPre: "+1 416 740 " },
      { line1: "50 Raffles Place, #28-02 Singapore Land Tower", line2: "Singapore 048623", telPre: "+65 6534 ", mobPre: "+65 9241 " },
      { line1: "111 SW Fifth Avenue, Suite 3100", line2: "Portland, OR 97204, USA", telPre: "+1 503 555 ", mobPre: "+1 503 680 " },
      { line1: "150 Second Avenue North, Floor 9", line2: "Minneapolis, MN 55401, USA", telPre: "+1 612 555 ", mobPre: "+1 612 735 " }
    ]
  },
  "zh-CN": {
    lastNames: [
      { t: "尤", r: "you" }, { t: "戚", r: "qi" }, { t: "喻", r: "yu" }, { t: "卢", r: "lu" },
      { t: "窦", r: "dou" }, { t: "章", r: "zhang" }, { t: "葛", r: "ge" }, { t: "奚", r: "xi" },
      { t: "鲁", r: "lu" }, { t: "昌", r: "chang" }, { t: "苗", r: "miao" }, { t: "凤", r: "feng" },
      { t: "叶", r: "ye" }, { t: "阎", r: "yan" }, { t: "俞", r: "yu" }, { t: "柳", r: "liu" },
      { t: "廉", r: "lian" }, { t: "钟", r: "zhong" }, { t: "苏", r: "su" }, { t: "贾", r: "jia" },
      { t: "贺", r: "he" }, { t: "龚", r: "gong" }, { t: "文", r: "wen" }, { t: "常", r: "chang" },
      { t: "武", r: "wu" }, { t: "乔", r: "qiao" }, { t: "赖", r: "lai" }, { t: "庞", r: "pang" },
      { t: "兰", r: "lan" }, { t: "殷", r: "yin" }, { t: "施", r: "shi" }, { t: "陶", r: "tao" }
    ],
    firstNames: [
      { t: "博文", r: "bowen" }, { t: "致远", r: "zhiyuan" }, { t: "明远", r: "mingyuan" }, { t: "浩宇", r: "haoyu" },
      { t: "宇航", r: "yuhang" }, { t: "嘉豪", r: "jiahao" }, { t: "旭东", r: "xudong" }, { t: "建华", r: "jianhua" },
      { t: "国栋", r: "guodong" }, { t: "立新", r: "lixin" }, { t: "晓峰", r: "xiaofeng" }, { t: "海燕", r: "haiyan" },
      { t: "晓红", r: "xiaohong" }, { t: "文静", r: "wenjing" }, { t: "雪梅", r: "xuemei" }, { t: "佳怡", r: "jiayi" },
      { t: "可馨", r: "kexin" }, { t: "心怡", r: "xinyi" }, { t: "梦瑶", r: "mengyao" }, { t: "晴雪", r: "qingxue" },
      { t: "安琪", r: "anqi" }, { t: "雅楠", r: "yanan" }, { t: "若雪", r: "ruoxue" }, { t: "涵宇", r: "hanyu" },
      { t: "奕辰", r: "yichen" }, { t: "一诺", r: "yinuo" }, { t: "启航", r: "qihang" }, { t: "毅", r: "yi" },
      { t: "朗", r: "lang" }, { t: "澄", r: "cheng" }, { t: "畅", r: "chang" }, { t: "岚", r: "lan" }
    ],
    enFirstNames: [
      "Allen", "Frank", "Gary", "Ivan", "Justin", "Kenneth", "Patrick",
      "Simon", "Tony", "Joyce", "Sharon", "Tracy", "Wendy", "Yvonne"
    ],
    companies: [
      { base: "华景智造装备", suffix: "有限公司", en: "Huajing Smart Equip Ltd.", domain: "hj-equip.cn" },
      { base: "瀚海云网科技", suffix: "股份有限公司", en: "Hanhai CloudNet Corp.", domain: "hh-cloud.cn" },
      { base: "金桥物流港务", suffix: "有限公司", en: "Jinqiao Logistics Ltd.", domain: "jq-logistics.cn" },
      { base: "瑞丰新能材料", suffix: "有限公司", en: "Ruifeng NewMat Inc.", domain: "rf-newmat.cn" },
      { base: "远航精密仪器", suffix: "股份有限公司", en: "Yuanhang Instruments Corp.", domain: "yh-inst.cn" },
      { base: "明德信息咨询", suffix: "有限公司", en: "Mingde Info Advisory Ltd.", domain: "md-advisory.cn" },
      { base: "科泰生物基因", suffix: "股份有限公司", en: "Ketai BioGene Corp.", domain: "kt-biogene.cn" },
      { base: "盛世数字孪生", suffix: "有限公司", en: "Shengshi Digital Twin Ltd.", domain: "ss-dtwin.cn" },
      { base: "恒通轨道交通", suffix: "有限公司", en: "Hengtong Rail Transit Ltd.", domain: "ht-rail.cn" },
      { base: "华辰环境治理", suffix: "有限公司", en: "Huachen EcoControl Ltd.", domain: "hc-eco.cn" },
      { base: "锦绣文化创意", suffix: "有限公司", en: "Jinxiu Creative Media Ltd.", domain: "jx-creative.cn" },
      { base: "卓远软件系统", suffix: "股份有限公司", en: "Zhuoyuan Software Corp.", domain: "zy-soft.cn" },
      { base: "康泰医学影像", suffix: "有限公司", en: "Kangtai Medical Imaging Ltd.", domain: "kt-imaging.cn" },
      { base: "丰收智慧农业", suffix: "股份有限公司", en: "Fengshou Smart Agri Corp.", domain: "fs-agri.cn" },
      { base: "天工自动化控制", suffix: "有限公司", en: "Tiangong Automation Ltd.", domain: "tg-auto.cn" },
      { base: "汇银资产托管", suffix: "有限公司", en: "Huiyin Asset Custody Ltd.", domain: "hy-custody.cn" },
      { base: "深蓝海洋传感", suffix: "有限公司", en: "DeepBlue Marine Sense Ltd.", domain: "db-marine.cn" },
      { base: "星河光电显示", suffix: "股份有限公司", en: "Xinghe OptoDisplay Corp.", domain: "xh-opto.cn" },
      { base: "青松绿色建筑", suffix: "有限公司", en: "Qingsong GreenBuild Ltd.", domain: "qs-green.cn" },
      { base: "飞跃低空智联", suffix: "有限公司", en: "Feiyue AeroLink Ltd.", domain: "fy-aero.cn" },
      { base: "安邦网络安全", suffix: "有限公司", en: "Anbang CyberSec Ltd.", domain: "ab-sec.cn" },
      { base: "永泰储能科技", suffix: "股份有限公司", en: "Yongtai Energy Storage Corp.", domain: "yt-storage.cn" }
    ],
    deptModifiers: [
      "供应链", "财务管理", "人力资源", "产品规划", "工业互联网", "技术支持",
      "北方大区", "海外拓展", "合规风控", "工程交付", "数据智能", "企业服务"
    ],
    deptHeads: ["团队", "部门", "科", "办公室", "委员会", "分部", "项目组"],
    titleModifiers: ["技术", "产品", "运营", "商务", "项目", "研发", "市场", "质量"],
    titleHeads: ["专员", "组长", "负责人", "研究员", "分析师", "策划师", "干事", "代表", "统筹"],
    bilingualTitles: [
      "Technical Lead", "Operations Director", "Project Supervisor", "Solution Analyst", "Marketing Head",
      "Quality Specialist", "Research Fellow", "Client Advisor", "Program Coordinator"
    ],
    slogans: [
      "以匠心造精品，以服务赢信赖。",
      "聚焦产业升级，共筑数字底座。",
      "专注核心技术，引领行业标准。",
      "开放协同，行稳致远。",
      "Quality Driven, Future Ready.",
      "Built on Trust and Engineering."
    ],
    addresses: [
      { line1: "北京市海淀区中关村东路1号", line2: "清华科技园创新大厦B座11层", telPre: "010-", mobPre: "+86 131 " },
      { line1: "上海市静安区南京西路1266号", line2: "恒隆广场办公楼二座29层", telPre: "021-", mobPre: "+86 132 " },
      { line1: "广东省深圳市南山区高新南一道9号", line2: "中科大厦16楼1608室", telPre: "0755-", mobPre: "+86 150 " },
      { line1: "浙江省杭州市西湖区教工路18号", line2: "欧美中心C座9层", telPre: "0571-", mobPre: "+86 151 " },
      { line1: "四川省成都市锦江区红星路三段1号", line2: "国际金融中心二号办公楼22层", telPre: "028-", mobPre: "+86 152 " },
      { line1: "广东省广州市越秀区东风中路410号", line2: "时代地产中心18楼", telPre: "020-", mobPre: "+86 153 " },
      { line1: "江苏省南京市鼓楼区中山北路2号", line2: "紫峰大厦办公区33层", telPre: "025-", mobPre: "+86 155 " },
      { line1: "北京市东城区东长安街1号", line2: "东方广场东一办公楼12层", telPre: "010-", mobPre: "+86 186 " },
      { line1: "上海市浦东新区世纪大道100号", line2: "环球金融中心35楼", telPre: "021-", mobPre: "+86 185 " }
    ]
  },
  "zh-TW": {
    lastNames: [
      { t: "馬", r: "ma" }, { t: "陸", r: "lu" }, { t: "賈", r: "chia" }, { t: "韋", r: "wei" },
      { t: "閻", r: "yen" }, { t: "呂", r: "lu" }, { t: "賀", r: "ho" }, { t: "龔", r: "kung" },
      { t: "嚴", r: "yen" }, { t: "覃", r: "chin" }, { t: "鮑", r: "pao" }, { t: "費", r: "fei" },
      { t: "霍", r: "huo" }, { t: "閔", r: "min" }, { t: "顧", r: "ku" }, { t: "畢", r: "pi" },
      { t: "聶", r: "nieh" }, { t: "萬", r: "wan" }, { t: "趙", r: "chao" }, { t: "於", r: "yu" },
      { t: "錢", r: "chien" }, { t: "湯", r: "tang" }, { t: "時", r: "shih" }, { t: "關", r: "kuan" },
      { t: "饒", r: "jao" }, { t: "譚", r: "tan" }, { t: "鄒", r: "tsou" }, { t: "儲", r: "chu" },
      { t: "柯", r: "ko" }, { t: "游", r: "yu" }, { t: "溫", r: "wen" }, { t: "翁", r: "weng" }
    ],
    firstNames: [
      { t: "家銘", r: "chiaming" }, { t: "志豪", r: "chihhao" }, { t: "冠廷", r: "kuanting" }, { t: "柏宇", r: "poyu" },
      { t: "子傑", r: "tzuchieh" }, { t: "彥霖", r: "yenlin" }, { t: "家瑋", r: "chiawei" }, { t: "宗祐", r: "tsungyu" },
      { t: "明翰", r: "minghan" }, { t: "書豪", r: "shuhao" }, { t: "建宇", r: "chienyu" }, { t: "弘文", r: "hungwen" },
      { t: "政宏", r: "chenghung" }, { t: "國華", r: "kuohua" }, { t: "世昌", r: "shihchang" }, { t: "家榮", r: "chiajung" },
      { t: "思妤", r: "szuyu" }, { t: "詩婷", r: "shihting" }, { t: "雅琪", r: "yachi" }, { t: "惠婷", r: "huiting" },
      { t: "淑婷", r: "shuting" }, { t: "佩君", r: "peichun" }, { t: "佩儀", r: "peiyi" }, { t: "宜蓁", r: "ichen" },
      { t: "心瑜", r: "hsinyu" }, { t: "子晴", r: "tzuching" }, { t: "品妍", r: "pinyen" }, { t: "羽彤", r: "yutung" },
      { t: "沛珊", r: "peishan" }, { t: "佳樺", r: "chiahua" }, { t: "宛蓉", r: "wanjung" }, { t: "詠心", r: "yunghsin" }
    ],
    enFirstNames: [
      "Calvin", "Darren", "Donald", "Edwin", "Eugene", "Gordon", "Jeffrey",
      "Warren", "Wesley", "Candy", "Elaine", "Maggie", "Rebecca", "Vanessa"
    ],
    companies: [
      { base: "台灣晶華光學", suffix: "股份有限公司", en: "Jinghua Optics Corp.", domain: "jinghua-opt.com.tw" },
      { base: "聯發智聯科技", suffix: "股份有限公司", en: "Lianfa SmartTech Inc.", domain: "lf-smart.com.tw" },
      { base: "中華精密工業", suffix: "股份有限公司", en: "Chunghwa Precision Corp.", domain: "ch-prec.com.tw" },
      { base: "大統醫療器材", suffix: "有限公司", en: "Tatung MedEquip Ltd.", domain: "tatung-med.com.tw" },
      { base: "富麗數位內容", suffix: "有限公司", en: "Fuli Digital Content Ltd.", domain: "fuli-dc.com.tw" },
      { base: "海峽航運物流", suffix: "股份有限公司", en: "Strait Shipping Corp.", domain: "strait-ship.com.tw" },
      { base: "北極星資通安全", suffix: "股份有限公司", en: "Polaris InfoSec Inc.", domain: "polaris-sec.com.tw" },
      { base: "綠島再生能源", suffix: "股份有限公司", en: "GreenIsland Energy Corp.", domain: "gi-energy.com.tw" },
      { base: "福爾摩沙生物科技", suffix: "股份有限公司", en: "Formosa BioTech Corp.", domain: "fm-biotech.com.tw" },
      { base: "金門高粱文創", suffix: "有限公司", en: "Kinmen Cultural Creative Ltd.", domain: "km-cc.com.tw" },
      { base: "桃園航空貨運", suffix: "股份有限公司", en: "Taoyuan Air Cargo Inc.", domain: "ty-cargo.com.tw" },
      { base: "蘭陽精密機械", suffix: "股份有限公司", en: "Lanyang Machinery Corp.", domain: "lanyang-m.com.tw" },
      { base: "中港國際貿易", suffix: "有限公司", en: "Harbour Intl Trading Ltd.", domain: "harbour-trd.com.hk" },
      { base: "九龍數位金融", suffix: "有限公司", en: "Kowloon FinTech Ltd.", domain: "kln-fintech.com.hk" },
      { base: "旺角智能零售", suffix: "有限公司", en: "MongKok Smart Retail Ltd.", domain: "mk-retail.com.hk" },
      { base: "荃灣航運顧問", suffix: "有限公司", en: "TsuenWan Maritime Ltd.", domain: "tw-maritime.com.hk" },
      { base: "銅鑼灣商務中心", suffix: "有限公司", en: "Causeway Business Ltd.", domain: "cw-biz.com.hk" },
      { base: "尖沙咀文化傳媒", suffix: "有限公司", en: "TST Media Group Ltd.", domain: "tst-media.com.hk" },
      { base: "沙田科學園微電子", suffix: "有限公司", en: "Shatin MicroSemi Ltd.", domain: "st-semi.com.hk" },
      { base: "嘉義農產科技", suffix: "股份有限公司", en: "Chiayi AgriTech Corp.", domain: "cy-agri.com.tw" },
      { base: "花蓮石材工藝", suffix: "有限公司", en: "Hualien Stone Craft Ltd.", domain: "hl-stone.com.tw" },
      { base: "赤柱海洋生物", suffix: "有限公司", en: "Stanley MarineBio Ltd.", domain: "stanley-bio.com.hk" }
    ],
    deptModifiers: [
      "海外業務", "財務會計", "人力資源", "法務合規", "專案管理", "系統整合",
      "技術支援", "商務開發", "品質保證", "國際採購", "數據分析", "營運策略"
    ],
    deptHeads: ["團隊", "部門", "科", "辦公室", "委員會", "分部", "專案組"],
    titleModifiers: ["技術", "產品", "營運", "商務", "研發", "行銷", "法務", "財務"],
    titleHeads: ["專員", "組長", "負責人", "研究員", "幹事", "企劃師", "領隊", "代表", "副理"],
    bilingualTitles: [
      "Deputy General Manager", "Regional Director", "Technical Architect", "Business Manager",
      "Marketing Lead", "Financial Controller", "Project Specialist", "Senior Analyst", "Client Director"
    ],
    slogans: [
      "立足台灣，連結全球產業。",
      "精進品質，共創商業新局。",
      "以人為本，數位轉型領航。",
      "誠信務實，深耕亞太服務。",
      "Innovation Built on Craft.",
      "Trusted Partner Across Borders."
    ],
    addresses: [
      { line1: "台北市內湖區瑞光路392號", line2: "科技大樓8樓", telPre: "+886 2 ", mobPre: "+886 911 " },
      { line1: "台北市大安區敦化南路二段99號", line2: "中鼎大樓15樓", telPre: "+886 2 ", mobPre: "+886 918 " },
      { line1: "桃園市中壢區高鐵站前西路一段268號", line2: "商務中心10樓", telPre: "+886 3 ", mobPre: "+886 928 " },
      { line1: "台中市北屯區文心路四段955號", line2: "凱撒商業大樓12樓", telPre: "+886 4 ", mobPre: "+886 932 " },
      { line1: "高雄市鼓山區明誠三路689號", line2: "金融企業廣場7樓", telPre: "+886 7 ", mobPre: "+886 952 " },
      { line1: "香港九龍觀塘巧明街100號", line2: "友邦九龍大樓21樓2105室", telPre: "+852 ", mobPre: "+852 9188 " },
      { line1: "香港新界沙田安平街6號", line2: "新貿中心B座11樓1108室", telPre: "+852 ", mobPre: "+852 6321 " },
      { line1: "新北市汐止區新台五路一段97號", line2: "遠雄U-TOWN A棟19樓", telPre: "+886 2 ", mobPre: "+886 963 " },
      { line1: "新竹縣竹北市光明六路東一段256號", line2: "生醫園區研發大樓5樓", telPre: "+886 3 ", mobPre: "+886 972 " }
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
      throw new Error(`特征下限无法满足: g/${lang}/${feat}`);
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
        origin: "s53g",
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
  const gCases = buildSplitCases("g", S53_SEEDS.g, usedPairs);

  const shuffleRng = createRng(S53_SEEDS.shuffle);
  const shuffled = shuffleWithRng(shuffleRng, gCases);

  return shuffled.map((item, idx) => {
    const id = "s53g_" + String(idx + 1).padStart(4, "0");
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
    // 双角斜切几何装饰 + 内框 + 底栏（s53g 中全库照常参与轮转）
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
    byLangSet[c.lang] = byLangSet[c.lang] || { g: 0 };
    byLangSet[c.lang][c.set]++;

    byLangTemplate[c.lang] = byLangTemplate[c.lang] || {};
    byLangTemplate[c.lang][c.template_id] = (byLangTemplate[c.lang][c.template_id] || 0) + 1;

    byLangFeature[c.lang] = byLangFeature[c.lang] || {};
    for (const f of c.features) {
      byLangFeature[c.lang][f] = byLangFeature[c.lang][f] || { g: 0, total: 0 };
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
