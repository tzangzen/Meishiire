const legacyRaw = (typeof require !== "undefined")
  ? require("./legacy_cases.json")
  : (typeof legacyCases !== "undefined" ? legacyCases : (window.legacyCases || []));
// Meishiire S15-A Synthetic Data Engine v2
// High-diversity dataset generator, realistic canvas renderer with 8 templates & physical photo distortions.

// 伪随机数发生器 (保持种子可重现)
let sfc_seed = 133742;
function rng() {
  let t = (sfc_seed += 0x6d2b79f5);
  t = Math.imul(t ^ (t >>> 15), t | 1);
  t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
}
function setRngSeed(s) { sfc_seed = s; }

// 允许的电话前缀字典（生成器与验证脚本共用）
const ALLOWED_PHONE_PREFIXES = {
  ja: ["03-", "06-", "052-", "092-", "+81 "],
  "zh-CN": ["010-", "021-", "0755-", "0571-", "+86 "],
  "zh-TW": ["+886 2 ", "+886 4 ", "+886 7 ", "+886 9", "+852 "],
  en: ["+1 ", "+44 ", "+65 "]
};

// --- 丰富词库池定义 ---
// 罗马字与拼音映射表（严格纯 ASCII 小写，不含任何非 ASCII 字符或变音符）
const ROMAJI_JA = {
  firstNames: {
    "太郎": "taro", "健太": "kenta", "拓也": "takuya", "翔太": "shota", "雅彦": "masahiko",
    "雄大": "yudai", "直樹": "naoki", "大輔": "daisuke", "亮": "ryo", "健": "ken",
    "誠": "makoto", "花子": "hanako", "美咲": "misaki", "陽菜": "hina", "結衣": "yui",
    "葵": "aoi", "さくら": "sakura", "彩": "aya", "優子": "yuko", "真由美": "mayumi",
    "翔": "sho", "蓮": "ren", "大地": "daichi", "翼": "tsubasa", "裕樹": "yuki",
    "裕子": "yuko", "麻衣": "mai", "千尋": "chihiro", "康平": "kohei", "淳": "jun",
    "隆": "takashi", "恵": "megumi", "智也": "tomoya", "涼介": "ryosuke", "遥": "haruka",
    "美穂": "miho", "啓介": "keisuke", "修平": "shuhei", "奈央": "nao", "里奈": "rina"
  },
  lastNames: {
    "佐藤": "sato", "鈴木": "suzuki", "高橋": "takahashi", "田中": "tanaka", "渡辺": "watanabe",
    "伊藤": "ito", "山本": "yamamoto", "中村": "nakamura", "小林": "kobayashi", "加藤": "kato",
    "吉田": "yoshida", "山田": "yamada", "佐々木": "sasaki", "山口": "yamaguchi", "松本": "matsumoto",
    "井上": "inoue", "木村": "kimura", "林": "hayashi", "斎藤": "saito", "清水": "shimizu",
    "山崎": "yamazaki", "森": "mori", "池田": "ikeda", "桥本": "hashimoto", "橋本": "hashimoto", "阿部": "abe",
    "石川": "ishikawa", "前田": "maeda", "藤田": "fujita", "小川": "ogawa", "岡田": "okada",
    "長谷川": "hasegawa", "村上": "murakami", "近藤": "kondo", "石井": "ishii", "後藤": "goto",
    "遠藤": "endo", "青木": "aoki", "坂本": "sakamoto", "斉藤": "saito", "福田": "fukuda"
  }
};

const PINYIN_ZH = {
  firstNames: {
    "建国": "jianguo", "志强": "zhiqiang", "晓明": "xiaoming", "伟": "wei", "磊": "lei",
    "洋": "yang", "勇": "yong", "军": "jun", "强": "qiang", "鹏": "peng",
    "杰": "jie", "涛": "tao", "超": "chao", "明": "ming", "刚": "gang",
    "平": "ping", "辉": "hui", "波": "bo", "秀英": "xiuying", "敏": "min",
    "静": "jing", "丽": "li", "芳": "fang", "艳": "yan", "娜": "na",
    "娟": "juan", "秀兰": "xiulan", "玉兰": "yulan", "婷": "ting", "慧": "hui",
    "莹": "ying", "琳": "lin", "雪": "xue", "晨": "chen", "宇": "yu",
    "浩": "hao", "子轩": "zixuan", "浩然": "haoran", "天明": "tianming", "家欣": "jiaxin"
  },
  lastNames: {
    "李": "li", "王": "wang", "张": "zhang", "刘": "liu", "陈": "chen",
    "杨": "yang", "赵": "zhao", "黄": "huang", "周": "zhou", "吴": "wu",
    "徐": "xu", "孙": "sun", "胡": "hu", "朱": "zhu", "高": "gao",
    "林": "lin", "何": "he", "郭": "guo", "马": "ma", "罗": "luo",
    "梁": "liang", "宋": "song", "郑": "zheng", "谢": "xie", "韩": "han",
    "唐": "tang", "冯": "feng", "于": "yu", "董": "dong", "萧": "xiao",
    "程": "cheng", "曹": "cao", "袁": "yuan", "邓": "deng", "许": "xu",
    "傅": "fu", "沈": "shen", "曾": "zeng", "彭": "peng", "吕": "lv"
  }
};

const VOCAB = {
  ja: {
    firstNames: ["太郎", "健太", "拓也", "翔太", "雅彦", "雄大", "直樹", "大輔", "亮", "健", "誠", "花子", "美咲", "陽菜", "結衣", "葵", "さくら", "彩", "優子", "真由美", "翔", "蓮", "大地", "翼", "裕樹", "裕子", "麻衣", "千尋", "康平", "淳", "隆", "恵", "智也", "涼介", "遥", "美穂", "啓介", "修平", "奈央", "里奈"],
    lastNames: ["佐藤", "鈴木", "高橋", "田中", "渡辺", "伊藤", "山本", "中村", "小林", "加藤", "吉田", "山田", "佐々木", "山口", "松本", "井上", "木村", "林", "斎藤", "清水", "山崎", "森", "池田", "橋本", "阿部", "石川", "前田", "藤田", "小川", "岡田", "長谷川", "村上", "近藤", "石井", "後藤", "遠藤", "青木", "坂本", "斉藤", "福田"],
    companies: [
      "株式会社フロンティアテック", "サトーロジスティクス株式会社", "大和精工株式会社", "東洋イノベーション株式会社", "日本デジタルソリューションズ株式会社",
      "三和マテリアル株式会社", "昭和電機産業株式会社", "東京アドバンスドシステムズ株式会社", "光洋商事株式会社", "新日本通商株式会社",
      "未来都市開発株式会社", "旭化研株式会社", "セントラルコンサルティング株式会社", "富士エンジニアリング株式会社", "帝国データネットワーク株式会社",
      "株式会社グローバルリンクス", "合同会社ネクストステージ", "株式会社クラフトワークス", "株式会社日本総合研究所", "大平洋交易株式会社"
    ],
    depts: ["ソリューション開発部", "営業統括部", "製造本部", "海外事業推進室", "経営企画部", "人事総務部", "デジタルマーケティング部", "品質保証部", "財務経理部", "研究開発本部"],
    titles: ["代表取締役社長", "取締役専務", "執行役員", "部長", "副部長", "課長", "課長補佐", "シニアエンジニア", "主任", "リーダー"],
    slogans: ["未来を創る、確かな技術力。", "信頼と革新で社会に貢献する。", "Delivering Value, Everyday.", "人と地球の豊かな未来へ。"],
    cities: [
      { pref: "東京都", city: "千代田区大手町1-2-1", bld: "大手町プレイスウエストタワー18F", zip: "〒100-0004", telPre: "03-" },
      { pref: "東京都", city: "港区六本木6-10-1", bld: "六本木ヒルズ森タワー24F", zip: "〒106-6124", telPre: "03-" },
      { pref: "大阪府", city: "大阪市北区梅田2-4-9", bld: "ブリーゼタワー12F", zip: "〒530-0001", telPre: "06-" },
      { pref: "愛知県", city: "名古屋市中村区名駅4-7-1", bld: "ミッドランドスクエア15F", zip: "〒450-6215", telPre: "052-" },
      { pref: "福岡県", city: "福岡市博多区博多駅前1-3-2", bld: "博多八百治ビル8F", zip: "〒812-0011", telPre: "092-" }
    ]
  },
  zh_CN: {
    firstNames: ["建国", "志强", "晓明", "伟", "磊", "洋", "勇", "军", "强", "鹏", "杰", "涛", "超", "明", "刚", "平", "辉", "波", "秀英", "敏", "静", "丽", "芳", "艳", "娜", "娟", "秀兰", "玉兰", "婷", "慧", "莹", "琳", "雪", "晨", "宇", "浩", "子轩", "浩然", "天明", "家欣"],
    lastNames: ["李", "王", "张", "刘", "陈", "杨", "赵", "黄", "周", "吴", "徐", "孙", "胡", "朱", "高", "林", "何", "郭", "马", "罗", "梁", "宋", "郑", "谢", "韩", "唐", "冯", "于", "董", "萧", "程", "曹", "袁", "邓", "许", "傅", "沈", "曾", "彭", "吕"],
    companies: [
      "北京华夏智创科技有限公司", "上海远景现代物流发展有限公司", "深圳市前海微讯网络技术有限公司", "广州越秀先进制造股份有限公司", "杭州云瀚数智软件科技有限公司",
      "苏州恒瑞智能装备制造有限公司", "成都天府软件研发中心有限公司", "武汉长江精密工业股份有限公司", "南京金陵供应链管理有限公司", "天津渤海重工装备有限公司",
      "青岛海川智能电气工程有限公司", "西安华秦航空测控技术有限公司", "厦门鹭岛光电科技开发有限公司", "无锡国盛半导体材料有限公司", "重庆两江汽车工程设计有限公司"
    ],
    depts: ["战略研发部", "海外业务拓展中心", "智能制造事业部", "供应链管理部", "市场营销中心", "行政人事部", "企业发展部", "解决方案架构部", "产品运营部"],
    titles: ["董事长兼总经理", "副总经理", "技术总监", "项目经理", "高级架构师", "营销总监", "商务主管", "高级工程师", "执行董事", "运营总监"],
    slogans: ["科技驱动创新，品质铸就信赖", "互联互通，共创卓越未来", "专注精密制造，服务全球工业", "智领未来，数字驱动"],
    cities: [
      { prov: "北京市", area: "海淀区中关村南大街5号", bld: "科技创新大厦A座1208室", telPre: "010-", mobilePre: "+86 138 " },
      { prov: "上海市", area: "浦东新区陆家嘴环路1000号", bld: "恒生银行大厦22楼", telPre: "021-", mobilePre: "+86 139 " },
      { prov: "广东省", area: "深圳市南山区科技南十二路28号", bld: "粤港澳大湾区智谷B座8F", telPre: "0755-", mobilePre: "+86 186 " },
      { prov: "浙江省", area: "杭州市余杭区文一西路969号", bld: "阿里巴巴西溪园区旁数智大厦", telPre: "0571-", mobilePre: "+86 135 " }
    ]
  },
  zh_TW: {
    firstNames: ["俊傑", "家豪", "志明", "冠宇", "伯翰", "宗翰", "承恩", "宇軒", "偉誠", "柏霖", "淑芬", "美玲", "雅婷", "詠晴", "子涵", "怡君", "詩涵", "欣怡", "佳蓉", "慧君", "大文", "志剛", "天佑", "國榮", "佩珊", "嘉欣", "美華", "文強", "耀輝", "展鵬"],
    lastNames: ["陳", "林", "黃", "張", "李", "王", "吳", "劉", "蔡", "楊", "許", "鄭", "謝", "洪", "郭", "邱", "曾", "廖", "賴", "徐", "周", "葉", "蘇", "莊", "江", "何", "蕭", "羅", "高", "簡"],
    companies_tw: [
      "台灣光寶創新股份有限公司", "聯誠科技整合股份有限公司", "富邦聯合資產顧問股份有限公司", "敦南數位互動科技股份有限公司", "欣華精密模具工業股份有限公司",
      "藍天航太複合材料有限公司", "鼎新商業智慧解決方案有限公司", "大安生醫創新研發股份有限公司"
    ],
    companies_hk: [
      "香港卓越貿易顧問有限公司", "環球數碼媒體製作有限公司", "維港金融控股集團有限公司", "太古航運物流服務有限公司", "九龍聯合置業投資顧問有限公司"
    ],
    depts: ["海外事業處", "數位轉型推動小組", "全球採購部", "財務規劃中心", "商務拓展部", "技術研發處", "市場戰略室"],
    titles: ["董事總經理", "資深副總裁", "執行副總", "資深專案經理", "首席架構師", "營運總監", "業務協理", "資深顧問"],
    cities_tw: [
      { addr: "台北市信義區信義路五段7號", tel: "+886 2 2345 6789", mobPre: "+886 912 " },
      { addr: "台中市西屯區台灣大道三段99號", tel: "+886 4 2228 9111", mobPre: "+886 921 " },
      { addr: "高雄市苓雅區四維三路2號", tel: "+886 7 336 8333", mobPre: "+886 988 " }
    ],
    cities_hk: [
      { addr: "香港中環金融街8號國際金融中心二期36樓", tel: "+852 2500 0000", mobPre: "+852 9123 " },
      { addr: "香港九龍尖沙咀海港城海洋中心14樓1408室", tel: "+852 3100 0000", mobPre: "+852 6234 " },
      { addr: "香港銅鑼灣告士打道311號皇室大廈20樓", tel: "+852 2890 0000", mobPre: "+852 5345 " }
    ]
  },
  en: {
    firstNames: ["Oliver", "George", "Arthur", "Noah", "Harry", "Leo", "Muhammad", "Jack", "Charlie", "Henry", "Olivia", "Amelia", "Isla", "Ava", "Mia", "Ivy", "Lily", "Freya", "Florence", "Emily", "William", "James", "Benjamin", "Lucas", "Alexander", "Daniel", "Matthew", "Sophia", "Charlotte", "Emma"],
    lastNames: ["Smith", "Jones", "Taylor", "Brown", "Williams", "Wilson", "Johnson", "Davies", "Robinson", "Wright", "Thompson", "Evans", "Walker", "White", "Roberts", "Green", "Hall", "Thomas", "Clarke", "Jackson", "Wood", "Harris", "Edwards", "Turner", "Martin", "Cooper", "Hill", "Ward", "Hughes", "Moore"],
    companies: [
      "Apex Global Technologies Inc.", "Vanguard Logistics Partners Ltd.", "Pinnacle Strategic Advisory LLC", "Crestview Capital Management", "Horizon Digital Solutions Corp.",
      "Silverline Industrial Robotics", "Nexus Enterprise Software Ltd.", "Beacon Marine Services Group", "Sterling & Cross Legal Partners", "BlueShift Cloud Innovations Inc.",
      "OmniHealth Diagnostics Inc.", "Trident Renewable Energy Group", "Summit Aerospace Components Ltd."
    ],
    depts: ["Global Operations", "Enterprise Solutions", "Strategic Advisory", "Cloud Infrastructure", "Corporate Affairs", "Client Relations", "Mergers & Acquisitions", "Human Resources"],
    titles: ["Managing Director", "Chief Technology Officer", "Vice President", "Senior Solutions Architect", "Director of Business Development", "Lead Consultant", "Head of Compliance", "Principal Engineer"],
    locations: [
      { addr: "100 Wall Street, 18th Floor, New York, NY 10005, USA", tel: "+1 212 555 ", web: "www.apex-tech.com" },
      { addr: "550 Montgomery St, Suite 700, San Francisco, CA 94111, USA", tel: "+1 415 555 ", web: "www.vanguard-logistics.com" },
      { addr: "1 Canada Square, Canary Wharf, London E14 5AA, United Kingdom", tel: "+44 20 7946 ", web: "www.crestview-cap.co.uk" },
      { addr: "10 Collyer Quay, #10-01 Ocean Financial Centre, Singapore 049315", tel: "+65 6789 ", web: "www.nexus-solutions.sg" }
    ]
  }
};

// 预定义色板
const PALETTES = [
  { bg: "#ffffff", primary: "#1a2735", secondary: "#475569", accent: "#2563eb", brandBg: "#f8fafc" },
  { bg: "#fafaf9", primary: "#1c1917", secondary: "#57534e", accent: "#0d9488", brandBg: "#e7e5e4" },
  { bg: "#ffffff", primary: "#0f172a", secondary: "#334155", accent: "#d97706", brandBg: "#1e293b", brandText: "#ffffff" },
  { bg: "#f8fafc", primary: "#0284c7", secondary: "#334155", accent: "#0369a1", brandBg: "#e0f2fe" },
  { bg: "#ffffff", primary: "#1e1b4b", secondary: "#4338ca", accent: "#4f46e5", brandBg: "#eef2ff" }
];

// 提取卡片绘制中产生的所有真实可见文本字符串
function getCardRenderedTexts(item) {
  const d = item.c || {};
  const texts = [];
  if (d.name) texts.push(d.name);
  if (d.subName) texts.push(d.subName);
  if (d.co) texts.push(d.co);
  if (d.slogan) texts.push(d.slogan);
  if (d.dept) texts.push(d.dept);
  if (d.ti) texts.push(d.ti);
  if (d.tel) texts.push(d.tel);
  if (d.mobile) texts.push(d.mobile);
  if (d.email) texts.push(d.email);
  if (d.web) texts.push(d.web);
  if (d.addr) texts.push(d.addr);
  if (d.kana) texts.push(d.kana);
  return texts;
}

// 模板定义
const TEMPLATES = {
  T1_CLASSIC_LEFT: function(ctx, w, h, data, pal) {
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(100, 90, 8, 80);
    ctx.fillStyle = pal.primary;
    ctx.font = "bold 50px sans-serif";
    ctx.fillText(data.co || "", 130, 140);
    if (data.slogan) {
      ctx.fillStyle = pal.secondary;
      ctx.font = "24px sans-serif";
      ctx.fillText(data.slogan, 130, 185);
    }
    let curY = 380;
    if (data.dept) {
      ctx.fillStyle = pal.secondary;
      ctx.font = "28px sans-serif";
      ctx.fillText(data.dept, 130, curY);
      curY += 45;
    }
    if (data.ti) {
      ctx.fillStyle = pal.secondary;
      ctx.font = "bold 30px sans-serif";
      ctx.fillText(data.ti, 130, curY);
      curY += 70;
    }
    ctx.fillStyle = pal.primary;
    ctx.font = "bold 74px sans-serif";
    ctx.fillText(data.name || "", 130, curY);
    let by = 680;
    ctx.fillStyle = pal.secondary;
    ctx.font = "26px sans-serif";
    if (data.tel) { ctx.fillText("TEL  " + data.tel, 130, by); by += 40; }
    if (data.email) { ctx.fillText("MAIL " + data.email, 130, by); by += 40; }
    if (data.addr) { ctx.fillText(data.addr, 130, by); }
  },
  T2_MODERN_CENTER: function(ctx, w, h, data, pal) {
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(0, 0, w, 16);
    ctx.textAlign = "center";
    ctx.fillStyle = pal.primary;
    ctx.font = "bold 46px sans-serif";
    ctx.fillText(data.co || "", w / 2, 160);
    ctx.font = "bold 78px sans-serif";
    ctx.fillText(data.name || "", w / 2, 430);
    const pos = [data.dept, data.ti].filter(Boolean).join("  ");
    if (pos) {
      ctx.fillStyle = pal.secondary;
      ctx.font = "30px sans-serif";
      ctx.fillText(pos, w / 2, 490);
    }
    ctx.fillStyle = pal.secondary;
    ctx.font = "25px sans-serif";
    let by = 680;
    if (data.tel || data.email) {
      ctx.fillText([data.tel, data.email].filter(Boolean).join("  |  "), w / 2, by);
      by += 45;
    }
    if (data.addr) ctx.fillText(data.addr, w / 2, by);
    ctx.textAlign = "left";
  },
  T3_RIGHT_ALIGNED: function(ctx, w, h, data, pal) {
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(w - 30, 0, 30, h);
    ctx.textAlign = "right";
    const rx = w - 100;
    ctx.fillStyle = pal.primary;
    ctx.font = "bold 52px sans-serif";
    ctx.fillText(data.co || "", rx, 140);
    if (data.dept) {
      ctx.fillStyle = pal.secondary;
      ctx.font = "28px sans-serif";
      ctx.fillText(data.dept, rx, 350);
    }
    if (data.ti) {
      ctx.fillStyle = pal.secondary;
      ctx.font = "bold 32px sans-serif";
      ctx.fillText(data.ti, rx, 395);
    }
    ctx.fillStyle = pal.primary;
    ctx.font = "bold 76px sans-serif";
    ctx.fillText(data.name || "", rx, 480);
    ctx.fillStyle = pal.secondary;
    ctx.font = "25px sans-serif";
    let by = 660;
    if (data.tel) { ctx.fillText("T. " + data.tel, rx, by); by += 40; }
    if (data.email) { ctx.fillText("E. " + data.email, rx, by); by += 40; }
    if (data.addr) { ctx.fillText(data.addr, rx, by); }
    ctx.textAlign = "left";
  },
  T4_SPLIT_HORIZONTAL: function(ctx, w, h, data, pal) {
    const topH = 260;
    ctx.fillStyle = pal.brandBg;
    ctx.fillRect(0, 0, w, topH);
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, topH, w, h - topH);
    ctx.fillStyle = pal.brandText || pal.primary;
    ctx.font = "bold 52px sans-serif";
    ctx.fillText(data.co || "", 120, 140);
    if (data.slogan) {
      ctx.fillStyle = pal.accent;
      ctx.font = "24px sans-serif";
      ctx.fillText(data.slogan, 120, 190);
    }
    ctx.fillStyle = pal.primary;
    ctx.font = "bold 76px sans-serif";
    ctx.fillText(data.name || "", 120, 460);
    const sub = [data.dept, data.ti].filter(Boolean).join("  ");
    if (sub) {
      ctx.fillStyle = pal.secondary;
      ctx.font = "30px sans-serif";
      ctx.fillText(sub, 120, 520);
    }
    ctx.fillStyle = pal.secondary;
    ctx.font = "26px sans-serif";
    let by = 680;
    if (data.tel) { ctx.fillText(data.tel, 120, by); by += 42; }
    if (data.email) { ctx.fillText(data.email, 120, by); by += 42; }
    if (data.addr) ctx.fillText(data.addr, 120, by);
  },
  T5_SPLIT_TWO_COL: function(ctx, w, h, data, pal) {
    const colW = 520;
    ctx.fillStyle = pal.brandBg;
    ctx.fillRect(0, 0, colW, h);
    ctx.fillStyle = pal.bg;
    ctx.fillRect(colW, 0, w - colW, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(colW - 8, 0, 8, h);
    ctx.fillStyle = pal.brandText || pal.primary;
    ctx.font = "bold 44px sans-serif";
    ctx.fillText(data.co || "", 80, 200);
    if (data.slogan) {
      ctx.font = "22px sans-serif";
      ctx.fillStyle = pal.secondary;
      ctx.fillText(data.slogan, 80, 260);
    }
    const rx = colW + 100;
    ctx.fillStyle = pal.primary;
    ctx.font = "bold 76px sans-serif";
    ctx.fillText(data.name || "", rx, 320);
    if (data.dept) {
      ctx.fillStyle = pal.secondary;
      ctx.font = "28px sans-serif";
      ctx.fillText(data.dept, rx, 390);
    }
    if (data.ti) {
      ctx.fillStyle = pal.secondary;
      ctx.font = "bold 32px sans-serif";
      ctx.fillText(data.ti, rx, 440);
    }
    let by = 590;
    ctx.fillStyle = pal.secondary;
    ctx.font = "26px sans-serif";
    if (data.tel) { ctx.fillText("TEL  " + data.tel, rx, by); by += 45; }
    if (data.email) { ctx.fillText("MAIL " + data.email, rx, by); by += 45; }
    if (data.addr) ctx.fillText(data.addr, rx, by);
  },
  T6_NAME_TOP_HERO: function(ctx, w, h, data, pal) {
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.primary;
    ctx.font = "bold 88px sans-serif";
    ctx.fillText(data.name || "", 120, 220);
    const pos = [data.ti, data.dept].filter(Boolean).join("  /  ");
    if (pos) {
      ctx.fillStyle = pal.accent;
      ctx.font = "bold 32px sans-serif";
      ctx.fillText(pos, 120, 290);
    }
    ctx.fillStyle = "#cbd5e1";
    ctx.fillRect(120, 360, w - 240, 3);
    ctx.fillStyle = pal.primary;
    ctx.font = "bold 44px sans-serif";
    ctx.fillText(data.co || "", 120, 480);
    ctx.fillStyle = pal.secondary;
    ctx.font = "26px sans-serif";
    let by = 600;
    if (data.tel) { ctx.fillText(data.tel, 120, by); by += 45; }
    if (data.email) { ctx.fillText(data.email, 120, by); by += 45; }
    if (data.addr) ctx.fillText(data.addr, 120, by);
  },
  T7_COMPACT_DENSE: function(ctx, w, h, data, pal) {
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.strokeStyle = "#e2e8f0";
    ctx.lineWidth = 4;
    ctx.strokeRect(40, 40, w - 80, h - 80);
    ctx.fillStyle = pal.primary;
    ctx.font = "bold 42px sans-serif";
    ctx.fillText(data.co || "", 90, 130);
    ctx.font = "bold 68px sans-serif";
    ctx.fillText(data.name || "", 90, 320);
    const pos = [data.dept, data.ti].filter(Boolean).join(" | ");
    if (pos) {
      ctx.fillStyle = pal.accent;
      ctx.font = "bold 28px sans-serif";
      ctx.fillText(pos, 90, 380);
    }
    ctx.fillStyle = pal.secondary;
    ctx.font = "24px sans-serif";
    let by = 540;
    if (data.tel) { ctx.fillText("T: " + data.tel, 90, by); by += 40; }
    if (data.mobile) { ctx.fillText("M: " + data.mobile, 90, by); by += 40; }
    if (data.email) { ctx.fillText("E: " + data.email, 90, by); by += 40; }
    if (data.addr) ctx.fillText(data.addr, 90, by);
  },
  T8_JAPANESE_VERTICAL: function(ctx, w, h, data, pal) {
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    function drawV(txt, x, startY, font, fill) {
      ctx.fillStyle = fill;
      ctx.font = font;
      const sizeMatch = font.match(/(\d+)px/);
      const fs = sizeMatch ? parseInt(sizeMatch[1]) : 30;
      let y = startY;
      for (const ch of txt) {
        if (ch === " " || ch === " ") {
          y += fs * 0.8;
          continue;
        }
        ctx.fillText(ch, x, y);
        y += fs * 1.15;
      }
    }
    drawV(data.co || "", w - 160, 100, "bold 44px sans-serif", pal.primary);
    if (data.dept) drawV(data.dept, w - 240, 180, "28px sans-serif", pal.secondary);
    if (data.ti) drawV(data.ti, w - 310, 200, "bold 30px sans-serif", pal.accent);
    drawV(data.name || "", w - 420, 180, "bold 78px sans-serif", pal.primary);
    ctx.fillStyle = pal.secondary;
    ctx.font = "25px sans-serif";
    let ly = 600;
    if (data.addr) { ctx.fillText(data.addr, 100, ly); ly += 45; }
    if (data.tel) { ctx.fillText("TEL " + data.tel, 100, ly); ly += 45; }
    if (data.email) ctx.fillText(data.email, 100, ly);
  }
};

function drawCard(canvas, item, applyNoise = true) {
  const ctx = canvas.getContext("2d");
  const w = canvas.width;
  const h = canvas.height;
  const renderer = TEMPLATES[item.template_id] || TEMPLATES.T1_CLASSIC_LEFT;
  renderer(ctx, w, h, item.c, item.palette);
  if (applyNoise && item.distortion && item.distortion.type === "photo") {
    applyPhysicalDistortions(ctx, w, h, item.distortion);
  }
}

function applyPhysicalDistortions(ctx, w, h, d) {
  if (d.shadow_type === "radial") {
    const rad = ctx.createRadialGradient(w * 0.3, h * 0.3, 100, w * 0.5, h * 0.5, w * 0.8);
    rad.addColorStop(0, "rgba(255,255,255,0.05)");
    rad.addColorStop(1, "rgba(0,0,0,0.18)");
    ctx.fillStyle = rad;
    ctx.fillRect(0, 0, w, h);
  } else {
    const lin = ctx.createLinearGradient(0, 0, w, h);
    lin.addColorStop(0, "rgba(0,0,0,0.02)");
    lin.addColorStop(1, "rgba(0,0,0,0.16)");
    ctx.fillStyle = lin;
    ctx.fillRect(0, 0, w, h);
  }
}

// 载入 legacy 57 条标准数据（在 Node 环境与浏览器环境均兼容）
function loadLegacyCases() {
  // 1. Node 环境优先从 legacy_cases.json 载入
  if (typeof module !== "undefined" && module.exports) {
    try {
      const fs = require("fs");
      const path = require("path");
      const p = path.resolve(__dirname, "legacy_cases.json");
      if (fs.existsSync(p)) {
        return JSON.parse(fs.readFileSync(p, "utf-8"));
      }
    } catch (e) {}
  }
  // 2. 浏览器环境兼容 window.legacyCases 与全局 legacyCases
  if (typeof window !== "undefined") {
    if (window.legacyCases && Array.isArray(window.legacyCases) && window.legacyCases.length > 0) {
      return window.legacyCases;
    }
    if (window.LEGACY_CASES_DATA && Array.isArray(window.LEGACY_CASES_DATA) && window.LEGACY_CASES_DATA.length > 0) {
      return window.LEGACY_CASES_DATA;
    }
  }
  if (typeof legacyCases !== "undefined" && Array.isArray(legacyCases) && legacyCases.length > 0) {
    return legacyCases;
  }
  throw new Error("CRITICAL: 无法加载旧用例数据集 legacy_cases (case_001..case_057)，浏览器中请检查 legacy_cases.js 是否正确在 synthesizer_logic.js 之前载入。");
}

// 核心：基于卡片实际渲染字段（c）派生完整的 15 字段 expected 对象
function deriveExpectedFromCard(item) {
  const c = item.c || {};
  return {
    lastName: item.expectedValues?.lastName || "",
    firstName: item.expectedValues?.firstName || "",
    lastNameKana: c.kana ? c.kana.split(/[\s ]+/)[0] || "" : "",
    firstNameKana: c.kana ? c.kana.split(/[\s ]+/)[1] || "" : "",
    company: c.co || "",
    department: c.dept || "",
    title: c.ti || "",
    phoneMain: c.tel ? c.tel.replace(/^TEL:\s*|^TEL\s*|^T:\s*|^T\.\s*/i, "").trim() : "",
    phoneDirect: "",
    phoneMobile: c.mobile ? c.mobile.replace(/^携帯:\s*|^M:\s*/i, "").trim() : "",
    fax: c.fax || "",
    email: c.email ? c.email.replace(/^E-mail:\s*|^Email:\s*|^MAIL\s*|^E\.\s*/i, "").trim() : "",
    website: c.web ? c.web.replace(/^HP:\s*|^URL:\s*/i, "").trim() : (c.addr?.includes(".com") ? "" : ""),
    address: c.addr || "",
    extraNotes: ""
  };
}

// 统一输出为评测读取的标准格式
function formatForGroundTruth(item) {
  return {
    id: item.caseId,
    set: item.set,
    category: item.category || item.cat || "",
    feature: item.feature || item.feat || "",
    image_filename: `${item.caseId}.jpg`,
    lang: item.lang,
    template_id: item.template_id,
    distortion: item.distortion,
    origin: item.origin,
    expected: item.expected
  };
}

function exportGroundTruthList(allCases) {
  return allCases.map(item => formatForGroundTruth(item));
}

// 构建完整 200 条数据集
function build200Cases() {
  setRngSeed(133742);
  const list = [];
  const legacyRaw = loadLegacyCases();

  // 1. 载入 1..57 旧用例，严格保持测试资源中的 set 与期望值（找不到直接中断报错，绝不使用占位默认值）
  for (let id = 1; id <= 57; id++) {
    const cid = "case_" + String(id).padStart(3, "0");
    const found = legacyRaw.find(x => x.id === cid);
    if (!found) {
      throw new Error(`CRITICAL: 未能在旧用例集中找到 ${cid}，禁止导出！`);
    }
    if (!found.expected || typeof found.expected !== "object") {
      throw new Error(`CRITICAL: 旧用例 ${cid} 缺少完整的 expected 数据，禁止导出！`);
    }

    let lang = "ja";
    if (id >= 19 && id <= 20) lang = "zh-CN";
    else if (id >= 21 && id <= 22) lang = "zh-TW";
    else if (id >= 23 && id <= 24) lang = "zh-CN";
    else if (id >= 25 && id <= 26) lang = "ja";
    else if (id >= 27 && id <= 34) lang = "en";
    else if (id === 40) lang = "zh-CN";

    const cardContent = found.input?.c || found.c;
    if (!cardContent) {
      throw new Error(`CRITICAL: 旧用例 ${cid} 缺少卡片渲染字段 c，禁止导出！`);
    }

    const baseItem = {
      id: id,
      caseId: cid,
      cat: found.category || "基础评测用例",
      category: found.category || "基础评测用例",
      feat: found.feature || "",
      feature: found.feature || "",
      set: found.set || ((id % 3 === 0) ? "val" : "tune"),
      origin: "legacy",
      lang: lang,
      template_id: cardContent.vert ? "T8_JAPANESE_VERTICAL" : "T1_CLASSIC_LEFT",
      distortion: { type: "clean" },
      palette: PALETTES[0],
      expected: found.expected,
      c: cardContent
    };
    list.push(baseItem);
  }

  // 2. 合成 58..200 (共 143 条新用例)
  // 分布：
  // 58..60: ja (3条)
  // 61..95: ja (35条) -> 合计 ja 38条
  // 96..130: zh-CN (35条)
  // 131..165: zh-TW (35条)
  // 166..200: en (35条)
  const templateKeysHoriz = ["T1_CLASSIC_LEFT", "T2_MODERN_CENTER", "T3_RIGHT_ALIGNED", "T4_SPLIT_HORIZONTAL", "T5_SPLIT_TWO_COL", "T6_NAME_TOP_HERO", "T7_COMPACT_DENSE"];

  for (let id = 58; id <= 200; id++) {
    const caseId = "case_" + String(id).padStart(3, "0");
    let lang = "ja";
    if (id >= 58 && id <= 95) lang = "ja";
    else if (id >= 96 && id <= 130) lang = "zh-CN";
    else if (id >= 131 && id <= 165) lang = "zh-TW";
    else lang = "en";

    // 模板分配策略：确保 T8 出现在日文和中文中；各模板均匀分布
    let template_id = "T1_CLASSIC_LEFT";
    if (lang === "ja" && (id % 5 === 0)) {
      template_id = "T8_JAPANESE_VERTICAL";
    } else {
      template_id = templateKeysHoriz[(id + Math.floor(id / 7)) % templateKeysHoriz.length];
    }

    // 扰动方案 (约 30% clean，70% 带物理拍摄扰动)
    const isClean = (id % 10 < 3);
    let distortion = { type: "clean" };
    if (!isClean) {
      distortion = {
        type: "photo",
        rotation_deg: Number(((rng() - 0.5) * 4.0).toFixed(2)),
        blur_px: Number((0.4 + rng() * 0.7).toFixed(2)),
        noise_level: Number((0.08 + rng() * 0.12).toFixed(3)),
        shadow_type: rng() > 0.5 ? "radial" : "linear"
      };
    }

    const pal = PALETTES[id % PALETTES.length];

    let nameStr = "", coStr = "", deptStr = "", tiStr = "", telStr = "", emailStr = "", addrStr = "", mobileStr = "", sloganStr = "";
    let lastName = "", firstName = "";

    if (lang === "ja") {
      lastName = VOCAB.ja.lastNames[(id * 3 + 7) % VOCAB.ja.lastNames.length];
      firstName = VOCAB.ja.firstNames[(id * 2 + 5) % VOCAB.ja.firstNames.length];
      nameStr = lastName + " " + firstName;
      coStr = VOCAB.ja.companies[id % VOCAB.ja.companies.length];
      deptStr = VOCAB.ja.depts[id % VOCAB.ja.depts.length];
      tiStr = VOCAB.ja.titles[id % VOCAB.ja.titles.length];
      const loc = VOCAB.ja.cities[id % VOCAB.ja.cities.length];
      const num4 = String(1000 + (id * 17) % 9000);
      telStr = `${loc.telPre}${String(2000 + id % 8000)}-${num4}`;
      const romFn = ROMAJI_JA.firstNames[firstName];
      const romLn = ROMAJI_JA.lastNames[lastName];
      if (!romFn || !romLn) {
        throw new Error(`CRITICAL: 日文姓名缺失罗马字映射: firstName=${firstName}, lastName=${lastName}`);
      }
      emailStr = `${romFn}.${romLn}@example.co.jp`;
      addrStr = `${loc.zip} ${loc.pref}${loc.city} ${loc.bld}`;
      if (id % 3 === 0) sloganStr = VOCAB.ja.slogans[id % VOCAB.ja.slogans.length];
    } else if (lang === "zh-CN") {
      lastName = VOCAB.zh_CN.lastNames[(id * 3 + 11) % VOCAB.zh_CN.lastNames.length];
      firstName = VOCAB.zh_CN.firstNames[(id * 2 + 13) % VOCAB.zh_CN.firstNames.length];
      nameStr = lastName + firstName;
      coStr = VOCAB.zh_CN.companies[id % VOCAB.zh_CN.companies.length];
      deptStr = VOCAB.zh_CN.depts[id % VOCAB.zh_CN.depts.length];
      tiStr = VOCAB.zh_CN.titles[id % VOCAB.zh_CN.titles.length];
      const loc = VOCAB.zh_CN.cities[id % VOCAB.zh_CN.cities.length];
      telStr = `${loc.telPre}88${String(1000 + id * 19).slice(0, 4)}66`;
      mobileStr = `${loc.mobilePre}138 ${String(1000 + (id * 31) % 9000)}`;
      const pyFn = PINYIN_ZH.firstNames[firstName];
      const pyLn = PINYIN_ZH.lastNames[lastName];
      if (!pyFn || !pyLn) {
        throw new Error(`CRITICAL: 中文姓名缺失拼音映射: firstName=${firstName}, lastName=${lastName}`);
      }
      emailStr = `${pyFn}.${pyLn}@example.com.cn`;
      addrStr = `${loc.prov}${loc.area}${loc.bld}`;
      if (id % 4 === 0) sloganStr = VOCAB.zh_CN.slogans[id % VOCAB.zh_CN.slogans.length];
    } else if (lang === "zh-TW") {
      const lnPool = VOCAB.zh_TW.lastNames;
      const fnPool = VOCAB.zh_TW.firstNames;
      const isHk = (id % 2 === 0);
      const coPool = isHk ? VOCAB.zh_TW.companies_hk : VOCAB.zh_TW.companies_tw;
      
      let lnIdx = (id * 13 + 5) % lnPool.length;
      let fnIdx = (id * 17 + 7) % fnPool.length;
      let coIdx = isHk ? ((id * 3 + Math.floor(id / 7)) % coPool.length) : ((id * 5) % coPool.length);

      // 冲突避让逻辑：保证 (人名, 公司) 配对全局唯一
      if (!list._twPairs) list._twPairs = new Set();
      while (list._twPairs.has(`${lnPool[lnIdx]}${fnPool[fnIdx]} @ ${coPool[coIdx]}`)) {
        fnIdx = (fnIdx + 1) % fnPool.length;
      }
      list._twPairs.add(`${lnPool[lnIdx]}${fnPool[fnIdx]} @ ${coPool[coIdx]}`);

      lastName = lnPool[lnIdx];
      firstName = fnPool[fnIdx];
      nameStr = lastName + firstName;
      coStr = coPool[coIdx];
      deptStr = VOCAB.zh_TW.depts[(id * 3 + 1) % VOCAB.zh_TW.depts.length];
      tiStr = VOCAB.zh_TW.titles[(id * 5 + 2) % VOCAB.zh_TW.titles.length];

      if (isHk) {
        const loc = VOCAB.zh_TW.cities_hk[id % VOCAB.zh_TW.cities_hk.length];
        telStr = `+852 ${2000 + (id * 13) % 7000} ${1000 + (id * 29) % 9000}`;
        addrStr = loc.addr;
        emailStr = `service${id}@example.com.hk`;
      } else {
        const loc = VOCAB.zh_TW.cities_tw[id % VOCAB.zh_TW.cities_tw.length];
        telStr = `${loc.tel.slice(0, 7)} ${2000 + (id * 17) % 7000}`;
        addrStr = loc.addr;
        emailStr = `service${id}@example.com.tw`;
      }
    } else { // en
      const fn = VOCAB.en.firstNames[(id * 3 + 3) % VOCAB.en.firstNames.length];
      const ln = VOCAB.en.lastNames[(id * 2 + 7) % VOCAB.en.lastNames.length];
      firstName = fn;
      lastName = ln;
      // 英文名严格名在前姓在后（与真实名片排印一致）
      nameStr = `${fn} ${ln}`;
      coStr = VOCAB.en.companies[id % VOCAB.en.companies.length];
      deptStr = VOCAB.en.depts[id % VOCAB.en.depts.length];
      tiStr = VOCAB.en.titles[id % VOCAB.en.titles.length];
      const loc = VOCAB.en.locations[id % VOCAB.en.locations.length];
      telStr = `${loc.tel}${String(1000 + (id * 23) % 9000)}`;
      const safeFn = fn.toLowerCase().replace(/[^a-z]/g, "");
      const safeLn = ln.toLowerCase().replace(/[^a-z]/g, "");
      if (!safeFn || !safeLn) {
        throw new Error(`CRITICAL: 英文姓名转换邮箱异常: fn=${fn}, ln=${ln}`);
      }
      emailStr = `${safeFn}.${safeLn}@example.com`;
      addrStr = loc.addr;
    }

    const cardData = {
      co: coStr,
      slogan: sloganStr,
      dept: deptStr,
      ti: tiStr,
      name: nameStr,
      tel: telStr,
      mobile: mobileStr,
      email: emailStr,
      addr: addrStr
    };

    const newItem = {
      id: id,
      caseId: caseId,
      cat: `合成多样性 (${lang})`,
      category: `合成多样性 (${lang})`,
      feat: `${lang} ${template_id} [${distortion.type}]`,
      feature: `${lang} ${template_id} [${distortion.type}]`,
      origin: "fresh",
      lang: lang,
      template_id: template_id,
      palette: pal,
      distortion: distortion,
      expectedValues: {
        lastName: lastName,
        firstName: firstName
      },
      c: cardData
    };
    newItem.expected = deriveExpectedFromCard(newItem);
    list.push(newItem);
  }

  // 3. 分层划分新用例的 set (tune 约 70%, val 约 30%)
  // 要求：val 中必须包含 tune 中完全没有的“模板 x 语言”独占组合
  // 设计：让 (T6_NAME_TOP_HERO x zh-TW) 和 (T5_SPLIT_TWO_COL x en) 专门设为 val 独占组合！
  const freshList = list.filter(x => x.id >= 58);
  for (const item of freshList) {
    // 独占组合强制进 val
    if (item.template_id === "T6_NAME_TOP_HERO" && item.lang === "zh-TW") {
      item.set = "val";
    } else if (item.template_id === "T5_SPLIT_TWO_COL" && item.lang === "en") {
      item.set = "val";
    } else {
      // 其余按模 10 保证每种语言约 28%~30% 进入 val
      item.set = (item.id % 10 === 1 || item.id % 10 === 4 || item.id % 10 === 8) ? "val" : "tune";
    }
  }

  // 确保总体 val 约占 30% (全集 200 条中 val 约为 60 条)
  let totalVal = list.filter(x => x.set === "val").length;
  // 微调使 val 落在 58 ~ 62 之间（目前 57 条 legacy 中有 17 条 val，143 条 fresh 中分配约 43 条 val，合计 60 条）
  for (let i = list.length - 1; i >= 57; i--) {
    const item = list[i];
    const isExclusive = (item.template_id === "T6_NAME_TOP_HERO" && item.lang === "zh-TW") ||
                        (item.template_id === "T5_SPLIT_TWO_COL" && item.lang === "en");
    if (isExclusive) continue; // 保护独占组合不被降级
    if (totalVal > 60 && item.set === "val") {
      item.set = "tune";
      totalVal--;
    } else if (totalVal < 60 && item.set === "tune") {
      item.set = "val";
      totalVal++;
    }
    if (totalVal === 60) break;
  }

  return list;
}

const ALL_200_CASES = build200Cases();

const exportedObj = {
  ALLOWED_PHONE_PREFIXES,
  VOCAB,
  PALETTES,
  TEMPLATES,
  drawCard,
  getCardRenderedTexts,
  applyPhysicalDistortions,
  build200Cases,
  deriveExpectedFromCard,
  formatForGroundTruth,
  exportGroundTruthList,
  ALL_200_CASES
};

if (typeof module !== "undefined" && module.exports) {
  module.exports = exportedObj;
}
if (typeof window !== "undefined") {
  Object.assign(window, exportedObj);
}
