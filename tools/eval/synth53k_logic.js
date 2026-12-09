// P53k 合成名片生成器纯逻辑模块（不依赖 canvas，可在 Node require 或 vm 沙盒运行）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53k.js tools/eval/output/s53k
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53k.js tools/eval/output/s53k

const S53_SEEDS = {
  k: 5351,
  shuffle: 5352
};

const S53_LANGS = ["ja", "en", "zh-CN", "zh-TW"];
const S53_SETS = ["k"];
const S53_SET_QUOTAS = { k: 150 }; // 每语言 150，合计 600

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
const S53_VOCAB = /*P55_VOCAB_BEGIN*/ {
  "ja": {
    "lastNames": [
      {
        "t": "飯塚",
        "r": "iizuka"
      },
      {
        "t": "石黒",
        "r": "ishiguro"
      },
      {
        "t": "磯部",
        "r": "isobe"
      },
      {
        "t": "市原",
        "r": "ichihara"
      },
      {
        "t": "稲垣",
        "r": "inagaki"
      },
      {
        "t": "上原",
        "r": "uehara"
      },
      {
        "t": "江藤",
        "r": "eto"
      },
      {
        "t": "大川",
        "r": "okawa"
      },
      {
        "t": "大木",
        "r": "oki"
      },
      {
        "t": "大杉",
        "r": "osugi"
      },
      {
        "t": "大森",
        "r": "omori"
      },
      {
        "t": "岡島",
        "r": "okajima"
      },
      {
        "t": "岡部",
        "r": "okabe"
      },
      {
        "t": "加賀",
        "r": "kaga"
      },
      {
        "t": "北島",
        "r": "kitajima"
      },
      {
        "t": "北野",
        "r": "kitano"
      },
      {
        "t": "黒川",
        "r": "kurokawa"
      },
      {
        "t": "小池",
        "r": "koike"
      },
      {
        "t": "小出",
        "r": "koide"
      },
      {
        "t": "小坂",
        "r": "kosaka"
      },
      {
        "t": "小杉",
        "r": "kosugi"
      },
      {
        "t": "小谷",
        "r": "kotani"
      },
      {
        "t": "小宮",
        "r": "komiya"
      },
      {
        "t": "佐伯",
        "r": "saeki"
      },
      {
        "t": "榊原",
        "r": "sakakibara"
      },
      {
        "t": "坂上",
        "r": "sakagami"
      },
      {
        "t": "坂口",
        "r": "sakaguchi"
      },
      {
        "t": "坂田",
        "r": "sakata"
      },
      {
        "t": "笹川",
        "r": "sasagawa"
      },
      {
        "t": "柴崎",
        "r": "shibasaki"
      },
      {
        "t": "島崎",
        "r": "shimazaki"
      },
      {
        "t": "島津",
        "r": "shimazu"
      }
    ],
    "firstNames": [
      {
        "t": "彰宏",
        "r": "akihiro"
      },
      {
        "t": "晃司",
        "r": "koji"
      },
      {
        "t": "明彦",
        "r": "akihiko"
      },
      {
        "t": "敦志",
        "r": "atsushi"
      },
      {
        "t": "郁夫",
        "r": "ikuo"
      },
      {
        "t": "英介",
        "r": "eisuke"
      },
      {
        "t": "英樹",
        "r": "hideki"
      },
      {
        "t": "悦子",
        "r": "etsuko"
      },
      {
        "t": "恵理",
        "r": "eri"
      },
      {
        "t": "一彦",
        "r": "kazuhiko"
      },
      {
        "t": "佳代",
        "r": "kayo"
      },
      {
        "t": "加奈",
        "r": "kana"
      },
      {
        "t": "貴史",
        "r": "takashi"
      },
      {
        "t": "輝彦",
        "r": "teruhiko"
      },
      {
        "t": "啓太",
        "r": "keita"
      },
      {
        "t": "圭吾",
        "r": "keigo"
      },
      {
        "t": "圭太",
        "r": "keita2"
      },
      {
        "t": "康介",
        "r": "kosuke"
      },
      {
        "t": "浩之",
        "r": "hiroyuki"
      },
      {
        "t": "剛史",
        "r": "tsuyoshi"
      },
      {
        "t": "聡美",
        "r": "satomi"
      },
      {
        "t": "紗季",
        "r": "saki"
      },
      {
        "t": "志保",
        "r": "shiho"
      },
      {
        "t": "茂樹",
        "r": "shigeki"
      },
      {
        "t": "繁雄",
        "r": "shigeo"
      },
      {
        "t": "俊輔",
        "r": "shunsuke2"
      },
      {
        "t": "純一",
        "r": "junichi"
      },
      {
        "t": "純子",
        "r": "junko"
      },
      {
        "t": "淳平",
        "r": "junpei"
      },
      {
        "t": "祥平",
        "r": "shohei"
      },
      {
        "t": "真一",
        "r": "shinichi"
      },
      {
        "t": "真司",
        "r": "shinji"
      }
    ],
    "companies": [
      {
        "base": "暁星精密",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Gyosei Precision Co., Ltd.",
        "domain": "gyosei-prec-jp.example.jp"
      },
      {
        "base": "朝霧電装",
        "suffix": "有限会社",
        "prefixSuffix": false,
        "en": "Asagiri Electronics Co., Ltd.",
        "domain": "asagiri-elec-jp.example.jp"
      },
      {
        "base": "葦原工業",
        "suffix": "合同会社",
        "prefixSuffix": true,
        "en": "Ashihara Industries Co., Ltd.",
        "domain": "ashihara-ind-jp.example.jp"
      },
      {
        "base": "天城建機",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Amagi Machinery Co., Ltd.",
        "domain": "amagi-mach-jp.example.jp"
      },
      {
        "base": "有明商事",
        "suffix": "有限会社",
        "prefixSuffix": true,
        "en": "Ariake Trading Co., Ltd.",
        "domain": "ariake-trade-jp.example.jp"
      },
      {
        "base": "淡路物産",
        "suffix": "合同会社",
        "prefixSuffix": false,
        "en": "Awaji Products Co., Ltd.",
        "domain": "awaji-prod-jp.example.jp"
      },
      {
        "base": "伊吹化学",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Ibuki Chemicals Co., Ltd.",
        "domain": "ibuki-chem-jp.example.jp"
      },
      {
        "base": "岩波技研",
        "suffix": "有限会社",
        "prefixSuffix": false,
        "en": "Iwanami Engineering Co., Ltd.",
        "domain": "iwanami-eng-jp.example.jp"
      },
      {
        "base": "梅園物流",
        "suffix": "合同会社",
        "prefixSuffix": true,
        "en": "Umezono Logistics Co., Ltd.",
        "domain": "umezono-logi-jp.example.jp"
      },
      {
        "base": "浦和光学",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Urawa Optics Co., Ltd.",
        "domain": "urawa-opt-jp.example.jp"
      },
      {
        "base": "英知精密",
        "suffix": "有限会社",
        "prefixSuffix": true,
        "en": "Eichi Precision Co., Ltd.",
        "domain": "eichi-prec-jp.example.jp"
      },
      {
        "base": "遠州電装",
        "suffix": "合同会社",
        "prefixSuffix": false,
        "en": "Enshu Electronics Co., Ltd.",
        "domain": "enshu-elec-jp.example.jp"
      },
      {
        "base": "大淀工業",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Oyodo Industries Co., Ltd.",
        "domain": "oyodo-ind-jp.example.jp"
      },
      {
        "base": "尾張建機",
        "suffix": "有限会社",
        "prefixSuffix": false,
        "en": "Owari Machinery Co., Ltd.",
        "domain": "owari-mach-jp.example.jp"
      },
      {
        "base": "春日商事",
        "suffix": "合同会社",
        "prefixSuffix": true,
        "en": "Kasuga Trading Co., Ltd.",
        "domain": "kasuga-trade-jp.example.jp"
      },
      {
        "base": "霞ヶ浦物産",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Kasumi Products Co., Ltd.",
        "domain": "kasumi-prod-jp.example.jp"
      },
      {
        "base": "葛城化学",
        "suffix": "有限会社",
        "prefixSuffix": true,
        "en": "Katsuragi Chemicals Co., Ltd.",
        "domain": "katsuragi-chem-jp.example.jp"
      },
      {
        "base": "鎌倉技研",
        "suffix": "合同会社",
        "prefixSuffix": false,
        "en": "Kamakura Engineering Co., Ltd.",
        "domain": "kamakura-eng-jp.example.jp"
      },
      {
        "base": "神楽物流",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Kagura Logistics Co., Ltd.",
        "domain": "kagura-logi-jp.example.jp"
      },
      {
        "base": "加茂光学",
        "suffix": "有限会社",
        "prefixSuffix": false,
        "en": "Kamo Optics Co., Ltd.",
        "domain": "kamo-opt-jp.example.jp"
      },
      {
        "base": "唐津精密",
        "suffix": "合同会社",
        "prefixSuffix": true,
        "en": "Karatsu Precision Co., Ltd.",
        "domain": "karatsu-prec-jp.example.jp"
      },
      {
        "base": "川越電装",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Kawagoe Electronics Co., Ltd.",
        "domain": "kawagoe-elec-jp.example.jp"
      }
    ],
    "deptModifiers": [
      "先端材料",
      "都市環境",
      "精密加工",
      "次世代エネルギー",
      "地域共創",
      "知能計測",
      "産業機器",
      "社会インフラ",
      "海洋開発",
      "航空宇宙",
      "医用機器",
      "光学デバイス"
    ],
    "deptHeads": [
      "研究センター",
      "支援室",
      "設計部",
      "製造部",
      "調査室",
      "出張所",
      "係"
    ],
    "titleModifiers": [
      "シニア",
      "チーフ",
      "エグゼクティブ",
      "リード",
      "プリンシパル",
      "第一",
      "第二",
      "第三"
    ],
    "titleHeads": [
      "パートナー",
      "オフィサー",
      "スーパーバイザー",
      "インストラクター",
      "ストラテジスト",
      "コントローラー",
      "オーディター",
      "リサーチャー",
      "館長"
    ],
    "bilingualTitles": [
      "Senior Technical Advisor",
      "Principal Systems Specialist",
      "Lead Product Planner",
      "Chief Quality Inspector",
      "Executive Research Fellow",
      "Associate Operations Coordinator",
      "Senior Plant Supervisor",
      "Lead Field Technician",
      "Principal Materials Researcher",
      "Senior Facility Engineer"
    ],
    "slogans": [
      "確かな技術で、暮らしの明日を支える",
      "精密さと誠実さで未来を拓く",
      "地域の産業とともに歩むものづくり",
      "現場の声から生まれる新しい価値",
      "安全と品質を第一に、社会へ貢献",
      "次世代へつなぐ持続可能な工業技術"
    ],
    "addresses": [
      {
        "line1": "〒113-1041 東京都千代田区神田小川町1-14-3",
        "line2": "小川町第一ビル 2F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒120-1178 東京都中央区日本橋富沢町8-12",
        "line2": "富沢スクエア 3F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "〒127-1315 東京都港区浜松町2-11-6",
        "line2": "浜松町ウエスト 4F",
        "telPre": "03-",
        "mobPre": "070-"
      },
      {
        "line1": "〒134-1452 東京都新宿区西早稲田3-19-8",
        "line2": "早稲田テック館 5F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒141-1589 東京都文京区本郷4-22-5",
        "line2": "本郷アカデミア 6F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "〒148-1726 東京都台東区浅草橋5-7-11",
        "line2": "浅草橋テラス 7F",
        "telPre": "03-",
        "mobPre": "070-"
      },
      {
        "line1": "〒155-1863 東京都墨田区錦糸3-16-4",
        "line2": "錦糸町センター 8F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒162-2000 東京都江東区豊洲4-9-18",
        "line2": "豊洲ベイフロント 9F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "〒169-2137 東京都品川区大崎2-15-9",
        "line2": "大崎ゲートビル 10F",
        "telPre": "03-",
        "mobPre": "070-"
      }
    ]
  },
  "en": {
    "titleModClasses": {
      "dict": [
        "Centre",
        "Laboratory",
        "R&D",
        "HR",
        "IT",
        "Administration"
      ],
      "lone": [
        "Acorn",
        "Agate",
        "Alder",
        "Almond",
        "Anchor",
        "Anvil",
        "Apple",
        "Apricot",
        "Arbor",
        "Arrow",
        "Aspen",
        "Aster",
        "Atlas",
        "Autumn",
        "Azalea",
        "Bamboo",
        "Banyan",
        "Barley",
        "Barrel",
        "Basalt",
        "Basket",
        "Beacon",
        "Beaver",
        "Beech",
        "Beetle",
        "Beryl",
        "Birch",
        "Bison",
        "Blossom",
        "Bluebell",
        "Bobcat",
        "Bonsai",
        "Boulder",
        "Bramble",
        "Breeze",
        "Briar",
        "Bridge",
        "Brook",
        "Buckle",
        "Buffalo",
        "Button",
        "Cactus",
        "Cairn",
        "Camellia",
        "Candle"
      ],
      "func": [
        "Acquisition",
        "Actuarial",
        "Advertising",
        "Advisory",
        "Allocation",
        "Appraisal",
        "Archiving",
        "Auditing",
        "Banking",
        "Branding",
        "Brokerage",
        "Budgeting",
        "Calibration",
        "Cataloging"
      ],
      "level": [
        "Adjunct",
        "Advanced",
        "Allied",
        "Alternate",
        "Apprentice",
        "Entry Level",
        "Mid Tier",
        "Auxiliary",
        "Cadet",
        "Central"
      ]
    },
    "lastNames": [
      "Bannister",
      "Ellsworth",
      "Fairchild",
      "Halstead",
      "Ingersoll",
      "Jermaine",
      "MacAllister",
      "Radcliffe",
      "Sanderson",
      "Tattersall",
      "Wainwright",
      "Ainsworth",
      "Carmichael",
      "Delaney",
      "Eastwood",
      "Fitzgerald",
      "Gainsborough",
      "Ironside",
      "Jessup",
      "Kingsley",
      "Langford",
      "Marlowe",
      "Northcott",
      "Overton",
      "Prescott",
      "Quigley",
      "Stafford",
      "Thackeray",
      "Upton",
      "Yardley",
      "Zeller",
      "Blackburn"
    ],
    "firstNames": [
      "Edmund",
      "Felicity",
      "Ignatius",
      "Lavinia",
      "Nadia",
      "Orson",
      "Penelope",
      "Quinton",
      "Rosalind",
      "Tabitha",
      "Veronica",
      "Winston",
      "Xenia",
      "Yolanda",
      "Clarence",
      "Delilah",
      "Elias",
      "Jocelyn",
      "Oswald",
      "Phoebe",
      "Reginald",
      "Sylvia",
      "Theodore",
      "Ursula",
      "Zeke",
      "Belinda",
      "Dorothea",
      "Ezekiel",
      "Juliet",
      "Loretta",
      "Priscilla",
      "Sabrina"
    ],
    "middleInitials": [
      "A.B.",
      "A.K.",
      "C.D.",
      "D.E.",
      "D.N.",
      "E.F.",
      "E.P.",
      "F.G.",
      "F.R.",
      "G.S.",
      "H.J.",
      "H.T.",
      "J.K."
    ],
    "companies": [
      {
        "base": "Alder Instruments",
        "suffix": "Inc.",
        "domain": "alder-instruments.example.com"
      },
      {
        "base": "Birchwood Manufacturing",
        "suffix": "LLC",
        "domain": "birchwood-manufacturing.example.com"
      },
      {
        "base": "Cedarcrest Precision",
        "suffix": "Corp.",
        "domain": "cedarcrest-precision.example.com"
      },
      {
        "base": "Dunmore Engineering",
        "suffix": "Ltd.",
        "domain": "dunmore-engineering.example.com"
      },
      {
        "base": "Elmdale Materials",
        "suffix": "LP",
        "domain": "elmdale-materials.example.com"
      },
      {
        "base": "Fernbrook Logistics",
        "suffix": "PLC",
        "domain": "fernbrook-logistics.example.com"
      },
      {
        "base": "Glenwood Packaging",
        "suffix": "Co.",
        "domain": "glenwood-packaging.example.com"
      },
      {
        "base": "Hawthorn Textiles",
        "suffix": "Inc.",
        "domain": "hawthorn-textiles.example.com"
      },
      {
        "base": "Ironbark Ceramics",
        "suffix": "LLC",
        "domain": "ironbark-ceramics.example.com"
      },
      {
        "base": "Juniper Metallurgy",
        "suffix": "Corp.",
        "domain": "juniper-metallurgy.example.com"
      },
      {
        "base": "Kestrel Photonics",
        "suffix": "Ltd.",
        "domain": "kestrel-photonics.example.com"
      },
      {
        "base": "Larkspur Robotics",
        "suffix": "LP",
        "domain": "larkspur-robotics.example.com"
      },
      {
        "base": "Mapleleaf Hydraulics",
        "suffix": "PLC",
        "domain": "mapleleaf-hydraulics.example.com"
      },
      {
        "base": "Northfield Acoustics",
        "suffix": "Co.",
        "domain": "northfield-acoustics.example.com"
      },
      {
        "base": "Oakridge Polymers",
        "suffix": "Inc.",
        "domain": "oakridge-polymers.example.com"
      },
      {
        "base": "Pinehurst Composites",
        "suffix": "LLC",
        "domain": "pinehurst-composites.example.com"
      },
      {
        "base": "Quarry Fasteners",
        "suffix": "Corp.",
        "domain": "quarry-fasteners.example.com"
      },
      {
        "base": "Redstone Bearings",
        "suffix": "Ltd.",
        "domain": "redstone-bearings.example.com"
      },
      {
        "base": "Silverwood Controls",
        "suffix": "LP",
        "domain": "silverwood-controls.example.com"
      },
      {
        "base": "Thornhill Turbines",
        "suffix": "PLC",
        "domain": "thornhill-turbines.example.com"
      },
      {
        "base": "Upland Instruments",
        "suffix": "Co.",
        "domain": "upland-instruments.example.com"
      },
      {
        "base": "Valeview Manufacturing",
        "suffix": "Inc.",
        "domain": "valeview-manufacturing.example.com"
      }
    ],
    "deptModifiers": [
      "Acoustics",
      "Agronomy",
      "Alloys",
      "Avionics",
      "Battery",
      "Biometrics",
      "Biotech",
      "Ceramics",
      "Chemistry",
      "Cleanroom",
      "Coatings",
      "Combustion"
    ],
    "deptHeads": [
      "Institute",
      "Station",
      "Guild",
      "Alliance",
      "Suite",
      "Cell",
      "Pod"
    ],
    "slogans": [
      "Engineering clarity for complex industries",
      "Precision crafted for lasting performance",
      "Building resilient supply chains worldwide",
      "Trusted metallurgy and smart manufacturing",
      "Delivering measurable quality every shift",
      "Advancing cleaner industrial production"
    ],
    "addresses": [
      {
        "line1": "412 Market St, Suite 200",
        "line2": "San Francisco, CA 94105",
        "telPre": "+1 415-555-",
        "mobPre": "+1 415-890-"
      },
      {
        "line1": "340 Madison Ave, Suite 251",
        "line2": "New York, NY 10173",
        "telPre": "+1 212-555-",
        "mobPre": "+1 917-420-"
      },
      {
        "line1": "75 State St, Suite 302",
        "line2": "Boston, MA 02109",
        "telPre": "+1 617-555-",
        "mobPre": "+1 617-830-"
      },
      {
        "line1": "1801 California St, Suite 319",
        "line2": "Denver, CO 80202",
        "telPre": "+1 303-555-",
        "mobPre": "+1 303-690-"
      },
      {
        "line1": "920 SW Sixth Ave, Suite 336",
        "line2": "Portland, OR 97204",
        "telPre": "+1 503-555-",
        "mobPre": "+1 503-720-"
      },
      {
        "line1": "250 S 5th St, Suite 353",
        "line2": "Minneapolis, MN 55402",
        "telPre": "+1 612-555-",
        "mobPre": "+1 612-480-"
      },
      {
        "line1": "14 Bishopsgate, Suite 370",
        "line2": "London EC2N 4BQ, UK",
        "telPre": "+44 20 7946 ",
        "mobPre": "+44 7700 900"
      },
      {
        "line1": "42 King St West, Suite 387",
        "line2": "Manchester M2 6AZ, UK",
        "telPre": "+44 161 496 ",
        "mobPre": "+44 7700 901"
      },
      {
        "line1": "91 George St, Suite 404",
        "line2": "Edinburgh EH2 3ES, UK",
        "telPre": "+44 131 496 ",
        "mobPre": "+44 7700 902"
      }
    ],
    "titleHeads": [
      "Officer",
      "Director",
      "Manager",
      "Engineer",
      "Architect",
      "President",
      "Consultant",
      "Analyst",
      "Specialist",
      "Counsel",
      "Lead",
      "Advisor",
      "Partner",
      "Associate",
      "Executive",
      "Coordinator",
      "Supervisor",
      "Representative",
      "Developer",
      "Designer",
      "Scientist",
      "Researcher",
      "Accountant",
      "Administrator",
      "Controller",
      "Strategist",
      "Planner",
      "Producer",
      "Editor",
      "Attorney",
      "Auditor",
      "Recruiter",
      "Technician",
      "Programmer",
      "Secretary",
      "Assistant",
      "Chairman",
      "Chairwoman",
      "Chairperson",
      "Principal",
      "Owner",
      "Founder",
      "Co-Founder",
      "Instructor",
      "Professor",
      "Lecturer",
      "Physician",
      "Treasurer",
      "Superintendent",
      "Liaison",
      "Practitioner",
      "Facilitator",
      "Estimator",
      "Inspector",
      "Investigator",
      "Curator",
      "Mediator",
      "Moderator",
      "Translator",
      "Evaluator",
      "Examiner",
      "Educator",
      "Negotiator",
      "Mentor",
      "Registrar",
      "Archivist",
      "Economist",
      "Therapist",
      "Pharmacist",
      "Psychologist",
      "Receptionist",
      "Journalist",
      "Technologist",
      "Publicist",
      "Chemist",
      "Biologist",
      "Geologist",
      "Trainer",
      "Buyer",
      "Dispatcher",
      "Reporter",
      "Writer",
      "Organizer",
      "Scheduler",
      "Surveyor",
      "Appraiser",
      "Underwriter",
      "Adjuster",
      "Photographer",
      "Teacher",
      "Lawyer",
      "Merchandiser",
      "Copywriter",
      "Statistician",
      "Clinician",
      "Librarian",
      "Electrician",
      "Attendant",
      "Agent",
      "Intern",
      "Clerk",
      "Trainee",
      "Notary",
      "Actuary",
      "Detective",
      "Nurse",
      "Foreman"
    ],
    "titleModWeights": {
      "lone": 0.46,
      "dict": 0.34,
      "func": 0.1,
      "level": 0.1
    },
    "titleModifiers": [
      "Acorn",
      "Agate",
      "Alder",
      "Almond",
      "Anchor",
      "Anvil",
      "Apple",
      "Apricot",
      "Arbor",
      "Arrow",
      "Aspen",
      "Aster",
      "Atlas",
      "Autumn",
      "Azalea",
      "Bamboo",
      "Banyan",
      "Barley",
      "Barrel",
      "Basalt",
      "Basket",
      "Beacon",
      "Beaver",
      "Beech",
      "Beetle",
      "Beryl",
      "Birch",
      "Bison",
      "Blossom",
      "Bluebell",
      "Bobcat",
      "Bonsai",
      "Boulder",
      "Bramble",
      "Breeze",
      "Briar",
      "Bridge",
      "Brook",
      "Buckle",
      "Buffalo",
      "Button",
      "Cactus",
      "Cairn",
      "Camellia",
      "Candle",
      "Centre",
      "Laboratory",
      "R&D",
      "HR",
      "IT",
      "Administration",
      "Acquisition",
      "Actuarial",
      "Advertising",
      "Advisory",
      "Allocation",
      "Appraisal",
      "Archiving",
      "Auditing",
      "Banking",
      "Branding",
      "Brokerage",
      "Budgeting",
      "Calibration",
      "Cataloging",
      "Adjunct",
      "Advanced",
      "Allied",
      "Alternate",
      "Apprentice",
      "Entry Level",
      "Mid Tier",
      "Auxiliary",
      "Cadet",
      "Central"
    ]
  },
  "zh-CN": {
    "lastNames": [
      {
        "t": "景",
        "r": "jing"
      },
      {
        "t": "寇",
        "r": "kou"
      },
      {
        "t": "牟",
        "r": "mu"
      },
      {
        "t": "皮",
        "r": "pi"
      },
      {
        "t": "丘",
        "r": "qiu"
      },
      {
        "t": "容",
        "r": "rong"
      },
      {
        "t": "谈",
        "r": "tan2"
      },
      {
        "t": "司马",
        "r": "sima"
      },
      {
        "t": "司空",
        "r": "sikong"
      },
      {
        "t": "司寇",
        "r": "sikou"
      },
      {
        "t": "东郭",
        "r": "dongguo"
      },
      {
        "t": "东门",
        "r": "dongmen"
      },
      {
        "t": "西门",
        "r": "ximen"
      },
      {
        "t": "南宫",
        "r": "nangong"
      },
      {
        "t": "南门",
        "r": "nanmen"
      },
      {
        "t": "北宫",
        "r": "beigong"
      },
      {
        "t": "尉迟",
        "r": "yuchi"
      },
      {
        "t": "公冶",
        "r": "gongye"
      },
      {
        "t": "公西",
        "r": "gongxi"
      },
      {
        "t": "公良",
        "r": "gongliang"
      },
      {
        "t": "公祖",
        "r": "gongzu"
      },
      {
        "t": "公仪",
        "r": "gongyi"
      },
      {
        "t": "长孙",
        "r": "zhangsun"
      },
      {
        "t": "独孤",
        "r": "dugu"
      },
      {
        "t": "钟离",
        "r": "zhongli"
      },
      {
        "t": "鲜于",
        "r": "xianyu"
      },
      {
        "t": "闾丘",
        "r": "lvqiu"
      },
      {
        "t": "闻人",
        "r": "wenren"
      },
      {
        "t": "赫连",
        "r": "helian"
      },
      {
        "t": "澹台",
        "r": "tantai"
      },
      {
        "t": "濮阳",
        "r": "puyang"
      },
      {
        "t": "淳于",
        "r": "chunyu"
      }
    ],
    "firstNames": [
      {
        "t": "安承",
        "r": "ancheng"
      },
      {
        "t": "柏恒",
        "r": "baiheng"
      },
      {
        "t": "博俊",
        "r": "bojun"
      },
      {
        "t": "晨林",
        "r": "chenlin"
      },
      {
        "t": "成晴",
        "r": "chengqing"
      },
      {
        "t": "承松",
        "r": "chengsong"
      },
      {
        "t": "达欣",
        "r": "daxin"
      },
      {
        "t": "德岩",
        "r": "deyan"
      },
      {
        "t": "东英",
        "r": "dongying"
      },
      {
        "t": "凡成",
        "r": "fancheng"
      },
      {
        "t": "芳浩",
        "r": "fanghao"
      },
      {
        "t": "飞静",
        "r": "feijing"
      },
      {
        "t": "峰亮",
        "r": "fengliang"
      },
      {
        "t": "海清",
        "r": "haiqing"
      },
      {
        "t": "涵思",
        "r": "hansi"
      },
      {
        "t": "浩晓",
        "r": "haoxiao"
      },
      {
        "t": "恒亚",
        "r": "hengya"
      },
      {
        "t": "宏逸",
        "r": "hongyi"
      },
      {
        "t": "华晨",
        "r": "huachen"
      },
      {
        "t": "辉涵",
        "r": "huihan"
      },
      {
        "t": "嘉锦",
        "r": "jiajin"
      },
      {
        "t": "建丽",
        "r": "jianli"
      },
      {
        "t": "健强",
        "r": "jianqiang"
      },
      {
        "t": "杰盛",
        "r": "jiesheng"
      },
      {
        "t": "洁翔",
        "r": "jiexiang"
      },
      {
        "t": "锦雅",
        "r": "jinya"
      },
      {
        "t": "静艺",
        "r": "jingyi"
      },
      {
        "t": "俊博",
        "r": "junbo"
      },
      {
        "t": "凯海",
        "r": "kaihai"
      },
      {
        "t": "康洁",
        "r": "kangjie"
      },
      {
        "t": "坤立",
        "r": "kunli"
      },
      {
        "t": "兰启",
        "r": "lanqi"
      }
    ],
    "enFirstNames": [
      "Bella",
      "Daisy",
      "Doris",
      "Eddie",
      "Eli",
      "Elisa",
      "Ellen",
      "Eva",
      "Hazel",
      "Holly",
      "Jenny",
      "Jerry",
      "Jesse",
      "Kelly"
    ],
    "companies": [
      {
        "base": "江海精密",
        "suffix": "有限公司",
        "en": "Jianghai Precision Co., Ltd.",
        "domain": "jianghai-prec-cn.example.cn"
      },
      {
        "base": "天衡工业",
        "suffix": "股份有限公司",
        "en": "Tianheng Industrial Co., Ltd.",
        "domain": "tianheng-ind-cn.example.cn"
      },
      {
        "base": "启航测控",
        "suffix": "科技有限公司",
        "en": "Qihang Instrumentation Co., Ltd.",
        "domain": "qihang-inst-cn.example.cn"
      },
      {
        "base": "远景光学",
        "suffix": "实业有限公司",
        "en": "Yuanjing Optics Co., Ltd.",
        "domain": "yuanjing-opt-cn.example.cn"
      },
      {
        "base": "华辰新材",
        "suffix": "有限公司",
        "en": "Huachen Materials Co., Ltd.",
        "domain": "huachen-mat-cn.example.cn"
      },
      {
        "base": "恒瑞物流",
        "suffix": "股份有限公司",
        "en": "Hengrui Logistics Co., Ltd.",
        "domain": "hengrui-logi-cn.example.cn"
      },
      {
        "base": "联创机电",
        "suffix": "科技有限公司",
        "en": "Lianchuang Electromechanical Co., Ltd.",
        "domain": "lianchuang-em-cn.example.cn"
      },
      {
        "base": "新锐环保",
        "suffix": "实业有限公司",
        "en": "Xinrui Environmental Co., Ltd.",
        "domain": "xinrui-env-cn.example.cn"
      },
      {
        "base": "博远装备",
        "suffix": "有限公司",
        "en": "Boyuan Equipment Co., Ltd.",
        "domain": "boyuan-eq-cn.example.cn"
      },
      {
        "base": "信达信息",
        "suffix": "股份有限公司",
        "en": "Xinda Information Co., Ltd.",
        "domain": "xinda-info-cn.example.cn"
      },
      {
        "base": "鼎盛精密",
        "suffix": "科技有限公司",
        "en": "Dingsheng Precision Co., Ltd.",
        "domain": "dingsheng-prec-cn.example.cn"
      },
      {
        "base": "明德工业",
        "suffix": "实业有限公司",
        "en": "Mingde Industrial Co., Ltd.",
        "domain": "mingde-ind-cn.example.cn"
      },
      {
        "base": "景泰测控",
        "suffix": "有限公司",
        "en": "Jingtai Instrumentation Co., Ltd.",
        "domain": "jingtai-inst-cn.example.cn"
      },
      {
        "base": "清源光学",
        "suffix": "股份有限公司",
        "en": "Qingyuan Optics Co., Ltd.",
        "domain": "qingyuan-opt-cn.example.cn"
      },
      {
        "base": "星河新材",
        "suffix": "科技有限公司",
        "en": "Xinghe Materials Co., Ltd.",
        "domain": "xinghe-mat-cn.example.cn"
      },
      {
        "base": "瑞丰物流",
        "suffix": "实业有限公司",
        "en": "Ruifeng Logistics Co., Ltd.",
        "domain": "ruifeng-logi-cn.example.cn"
      },
      {
        "base": "宏达机电",
        "suffix": "有限公司",
        "en": "Hongda Electromechanical Co., Ltd.",
        "domain": "hongda-em-cn.example.cn"
      },
      {
        "base": "骏捷环保",
        "suffix": "股份有限公司",
        "en": "Junjie Environmental Co., Ltd.",
        "domain": "junjie-env-cn.example.cn"
      },
      {
        "base": "科迪装备",
        "suffix": "科技有限公司",
        "en": "Kedi Equipment Co., Ltd.",
        "domain": "kedi-eq-cn.example.cn"
      },
      {
        "base": "智汇信息",
        "suffix": "实业有限公司",
        "en": "Zhihui Information Co., Ltd.",
        "domain": "zhihui-info-cn.example.cn"
      },
      {
        "base": "诚通精密",
        "suffix": "有限公司",
        "en": "Chengtong Precision Co., Ltd.",
        "domain": "chengtong-prec-cn.example.cn"
      },
      {
        "base": "安邦工业",
        "suffix": "股份有限公司",
        "en": "Anbang Industrial Co., Ltd.",
        "domain": "anbang-ind-cn.example.cn"
      }
    ],
    "deptModifiers": [
      "华北区域",
      "华东区域",
      "华南区域",
      "西南区域",
      "精密制造",
      "智能传感",
      "自动化控制",
      "材料测试",
      "光电技术",
      "热工设备",
      "流体动力",
      "能源管理"
    ],
    "deptHeads": [
      "业务部",
      "工程部",
      "制造部",
      "生产部",
      "品控部",
      "质检部",
      "采购部"
    ],
    "titleModifiers": [
      "海外",
      "集团",
      "业务",
      "工程",
      "制造",
      "行政",
      "审计",
      "信息"
    ],
    "titleHeads": [
      "实验员",
      "操作员",
      "检验员",
      "调度员",
      "采购员",
      "销售员",
      "客服专员",
      "行政专员",
      "产品经理"
    ],
    "bilingualTitles": [
      "Senior Project Engineer",
      "Regional Sales Manager",
      "Quality Assurance Specialist",
      "Lead Mechanical Designer",
      "Principal Process Analyst",
      "Operations Coordinator",
      "Technical Support Advisor",
      "Supply Chain Planner",
      "Financial Audit Specialist"
    ],
    "slogans": [
      "精益求精的工业制造伙伴",
      "以可靠技术服务现代产业",
      "专注精密测控与自动化方案",
      "严谨测试守护每一道工序",
      "绿色低碳驱动可持续发展",
      "扎实工艺打造耐用工业装备"
    ],
    "addresses": [
      {
        "line1": "北京市朝阳区建国路118号",
        "line2": "建国商务大厦 3层101室",
        "telPre": "010-",
        "mobPre": "+86 135 "
      },
      {
        "line1": "北京市海淀区中关村南大街34号",
        "line2": "中关村科技园 4层102室",
        "telPre": "010-",
        "mobPre": "+86 136 "
      },
      {
        "line1": "北京市西城区金融大街27号",
        "line2": "金融中心B座 5层103室",
        "telPre": "010-",
        "mobPre": "+86 137 "
      },
      {
        "line1": "北京市东城区王府井大街88号",
        "line2": "东城广场 6层104室",
        "telPre": "010-",
        "mobPre": "+86 138 "
      },
      {
        "line1": "北京市大兴区荣华南路15号",
        "line2": "亦庄产业园 8层106室",
        "telPre": "010-",
        "mobPre": "+86 150 "
      },
      {
        "line1": "上海市浦东新区世纪大道1568号",
        "line2": "世纪金融大厦 9层107室",
        "telPre": "021-",
        "mobPre": "+86 186 "
      },
      {
        "line1": "上海市黄浦区淮海中路333号",
        "line2": "淮海商业大厦 12层101室",
        "telPre": "021-",
        "mobPre": "+86 137 "
      },
      {
        "line1": "上海市长宁区虹桥路1438号",
        "line2": "虹桥商务中心 13层102室",
        "telPre": "021-",
        "mobPre": "+86 138 "
      },
      {
        "line1": "上海市闵行区申虹路928号",
        "line2": "虹桥汇广场 14层103室",
        "telPre": "021-",
        "mobPre": "+86 139 "
      }
    ]
  },
  "zh-TW": {
    "lastNames": [
      {
        "t": "喬",
        "r": "chiao2"
      },
      {
        "t": "繆",
        "r": "miao"
      },
      {
        "t": "牟",
        "r": "mou"
      },
      {
        "t": "卜",
        "r": "pu"
      },
      {
        "t": "駱",
        "r": "lo2"
      },
      {
        "t": "東郭",
        "r": "tungkuo"
      },
      {
        "t": "獨孤",
        "r": "tuku"
      },
      {
        "t": "赫連",
        "r": "helien"
      },
      {
        "t": "澹台",
        "r": "tantai"
      },
      {
        "t": "公冶",
        "r": "kungyeh"
      },
      {
        "t": "濮陽",
        "r": "puyang"
      },
      {
        "t": "淳于",
        "r": "chunyu"
      },
      {
        "t": "單于",
        "r": "chanyu"
      },
      {
        "t": "樊城",
        "r": "fancheng"
      },
      {
        "t": "谷",
        "r": "ku3"
      },
      {
        "t": "蒲",
        "r": "pu2"
      },
      {
        "t": "韋莊",
        "r": "weichuang"
      },
      {
        "t": "藍田",
        "r": "lantien"
      },
      {
        "t": "容",
        "r": "jung"
      },
      {
        "t": "司空",
        "r": "sikong"
      },
      {
        "t": "司寇",
        "r": "sikou"
      },
      {
        "t": "司城",
        "r": "sicheng"
      },
      {
        "t": "司鴻",
        "r": "sihong"
      },
      {
        "t": "東門",
        "r": "dongmen"
      },
      {
        "t": "西門",
        "r": "ximen"
      },
      {
        "t": "南門",
        "r": "nanmen"
      },
      {
        "t": "北宮",
        "r": "beigong"
      },
      {
        "t": "東宮",
        "r": "donggong"
      },
      {
        "t": "東野",
        "r": "dongye"
      },
      {
        "t": "東鄉",
        "r": "dongxiang"
      },
      {
        "t": "東里",
        "r": "dongli"
      },
      {
        "t": "公西",
        "r": "gongxi"
      }
    ],
    "firstNames": [
      {
        "t": "冠政",
        "r": "kuancheng"
      },
      {
        "t": "志文",
        "r": "chihwen"
      },
      {
        "t": "建豪",
        "r": "chienhao"
      },
      {
        "t": "家惠",
        "r": "chiahui"
      },
      {
        "t": "宗敏",
        "r": "tsungmin"
      },
      {
        "t": "政恩",
        "r": "chengen"
      },
      {
        "t": "明誠",
        "r": "mingcheng"
      },
      {
        "t": "俊良",
        "r": "chunliang"
      },
      {
        "t": "承福",
        "r": "chengfu"
      },
      {
        "t": "彥承",
        "r": "yencheng"
      },
      {
        "t": "信嘉",
        "r": "hsinchia"
      },
      {
        "t": "柏維",
        "r": "powei"
      },
      {
        "t": "偉靜",
        "r": "weiching"
      },
      {
        "t": "健慧",
        "r": "chienhui"
      },
      {
        "t": "國宣",
        "r": "kuohsuan"
      },
      {
        "t": "啓峰",
        "r": "chifeng"
      },
      {
        "t": "文平",
        "r": "wenping"
      },
      {
        "t": "博冠",
        "r": "pokuan"
      },
      {
        "t": "宏柏",
        "r": "hungpo"
      },
      {
        "t": "嘉哲",
        "r": "chiache"
      },
      {
        "t": "宇怡",
        "r": "yuyi"
      },
      {
        "t": "廷琪",
        "r": "tingchi"
      },
      {
        "t": "哲儀",
        "r": "cheyi"
      },
      {
        "t": "書倫",
        "r": "shulun"
      },
      {
        "t": "榮寬",
        "r": "jungkuan"
      },
      {
        "t": "智順",
        "r": "chihshun"
      },
      {
        "t": "翔家",
        "r": "hsiangchia"
      },
      {
        "t": "豪國",
        "r": "haokuo"
      },
      {
        "t": "銘智",
        "r": "mingchih"
      },
      {
        "t": "德佳",
        "r": "techia"
      },
      {
        "t": "維潔",
        "r": "weichieh"
      },
      {
        "t": "威晴",
        "r": "weiching"
      }
    ],
    "enFirstNames": [
      "Cheryl",
      "Connie",
      "Doris",
      "Eileen",
      "Esther",
      "Abner",
      "Adolphus",
      "Alberic",
      "Albion",
      "Aldous",
      "Aloysius",
      "Alphonse",
      "Amadeus",
      "Anatole"
    ],
    "companies": [
      {
        "base": "臺聯精密",
        "suffix": "股份有限公司",
        "en": "Tailien Precision Corp.",
        "domain": "tailien-prec-tw.example.tw"
      },
      {
        "base": "寶島電子",
        "suffix": "有限公司",
        "en": "Baodao Electronics Corp.",
        "domain": "baodao-elec-tw.example.tw"
      },
      {
        "base": "玉山工業",
        "suffix": "科技股份有限公司",
        "en": "Yushan Industrial Corp.",
        "domain": "yushan-ind-tw.example.tw"
      },
      {
        "base": "太魯光電",
        "suffix": "實業股份有限公司",
        "en": "Tailu Optronics Corp.",
        "domain": "tailu-opto-tw.example.tw"
      },
      {
        "base": "鹿港工程",
        "suffix": "科技股份有限公司",
        "en": "Lukang Engineering Corp.",
        "domain": "lukang-eng-tw.example.tw"
      },
      {
        "base": "大甲生技",
        "suffix": "實業股份有限公司",
        "en": "Dajia Biotech Corp.",
        "domain": "dajia-bio-tw.example.tw"
      },
      {
        "base": "旗津資訊",
        "suffix": "股份有限公司",
        "en": "Qijin Systems Corp.",
        "domain": "qijin-sys-tw.example.tw"
      },
      {
        "base": "澎湖機械",
        "suffix": "有限公司",
        "en": "Penghu Machinery Corp.",
        "domain": "penghu-mach-tw.example.tw"
      },
      {
        "base": "蘭陽精密",
        "suffix": "科技股份有限公司",
        "en": "Lanyang Precision Corp.",
        "domain": "lanyang-prec-tw.example.tw"
      },
      {
        "base": "關渡電子",
        "suffix": "實業股份有限公司",
        "en": "Guandu Electronics Corp.",
        "domain": "guandu-elec-tw.example.tw"
      },
      {
        "base": "陽明工業",
        "suffix": "股份有限公司",
        "en": "Yangming Industrial Corp.",
        "domain": "yangming-ind-tw.example.tw"
      },
      {
        "base": "東港光電",
        "suffix": "有限公司",
        "en": "Donggang Optronics Corp.",
        "domain": "donggang-opto-tw.example.tw"
      },
      {
        "base": "恆春材料",
        "suffix": "科技股份有限公司",
        "en": "Hengchun Materials Corp.",
        "domain": "hengchun-mat-tw.example.tw"
      },
      {
        "base": "清水航運",
        "suffix": "實業股份有限公司",
        "en": "Qingshui Shipping Corp.",
        "domain": "qingshui-ship-tw.example.tw"
      },
      {
        "base": "美濃工程",
        "suffix": "股份有限公司",
        "en": "Meinong Engineering Corp.",
        "domain": "meinong-eng-tw.example.tw"
      },
      {
        "base": "北港生技",
        "suffix": "有限公司",
        "en": "Beigang Biotech Corp.",
        "domain": "beigang-bio-tw.example.tw"
      },
      {
        "base": "大溪資訊",
        "suffix": "科技股份有限公司",
        "en": "Daxi Systems Corp.",
        "domain": "daxi-sys-tw.example.tw"
      },
      {
        "base": "三峽機械",
        "suffix": "實業股份有限公司",
        "en": "Sanxia Machinery Corp.",
        "domain": "sanxia-mach-tw.example.tw"
      },
      {
        "base": "九份精密",
        "suffix": "股份有限公司",
        "en": "Jiufen Precision Corp.",
        "domain": "jiufen-prec-tw.example.tw"
      },
      {
        "base": "平溪電子",
        "suffix": "有限公司",
        "en": "Pingxi Electronics Corp.",
        "domain": "pingxi-elec-tw.example.tw"
      },
      {
        "base": "鶯歌工業",
        "suffix": "科技股份有限公司",
        "en": "Yingge Industrial Corp.",
        "domain": "yingge-ind-tw.example.tw"
      },
      {
        "base": "竹南光電",
        "suffix": "實業股份有限公司",
        "en": "Zhunan Optronics Corp.",
        "domain": "zhunan-opto-tw.example.tw"
      }
    ],
    "deptModifiers": [
      "北區業務",
      "中區業務",
      "南區業務",
      "海外營運",
      "精密製造",
      "半導體製程",
      "自動化控制",
      "材料驗證",
      "光電研發",
      "熱流分析",
      "機構設計",
      "能源系統"
    ],
    "deptHeads": [
      "工程部",
      "製造部",
      "生產部",
      "品保部",
      "品管部",
      "採購部",
      "運籌部"
    ],
    "titleModifiers": [
      "海外",
      "集團",
      "工程",
      "生產",
      "運籌",
      "總務",
      "稽核",
      "資訊"
    ],
    "titleHeads": [
      "技術員",
      "檢驗員",
      "翻譯師",
      "編輯",
      "訓練師",
      "協調員",
      "調度員",
      "採購員",
      "業務員"
    ],
    "bilingualTitles": [
      "Regional Sales Manager",
      "Quality Assurance Specialist",
      "Lead Mechanical Designer",
      "Principal Systems Analyst",
      "Operations Coordinator",
      "Technical Support Advisor",
      "Supply Chain Planner",
      "Financial Audit Specialist",
      "Corporate Legal Counsel"
    ],
    "slogans": [
      "精實製造，守護每份託付",
      "以可靠工程技術服務產業",
      "專注精密量測與自動化方案",
      "嚴謹驗證確保產品一貫品質",
      "節能減碳推動永續工業發展",
      "紮實工藝打造高耐用工業設備"
    ],
    "addresses": [
      {
        "line1": "臺北市信義區松仁路89號",
        "line2": "松仁商業大樓 4樓之1",
        "telPre": "+886 2 ",
        "mobPre": "+886 912-"
      },
      {
        "line1": "臺北市大安區敦化南路二段216號",
        "line2": "敦南金融廣場 5樓之2",
        "telPre": "+886 2 ",
        "mobPre": "+886 922-"
      },
      {
        "line1": "臺北市中山區南京東路三段131號",
        "line2": "南京經貿大樓 6樓之3",
        "telPre": "+886 2 ",
        "mobPre": "+886 933-"
      },
      {
        "line1": "臺北市松山區民生東路四段133號",
        "line2": "民生科技中心 7樓之4",
        "telPre": "+886 2 ",
        "mobPre": "+886 955-"
      },
      {
        "line1": "臺北市內湖區瑞光路478號",
        "line2": "內科企業總部 8樓之5",
        "telPre": "+886 2 ",
        "mobPre": "+886 988-"
      },
      {
        "line1": "臺北市南港區經貿二路188號",
        "line2": "南港軟體園區 9樓之6",
        "telPre": "+886 2 ",
        "mobPre": "+886 912-"
      },
      {
        "line1": "臺北市中正區忠孝西路一段66號",
        "line2": "站前商業大樓 10樓之1",
        "telPre": "+886 2 ",
        "mobPre": "+886 922-"
      },
      {
        "line1": "臺北市大同區承德路一段17號",
        "line2": "承德辦公中心 11樓之2",
        "telPre": "+886 2 ",
        "mobPre": "+886 933-"
      },
      {
        "line1": "新北市中和區連城路268號",
        "line2": "中和產業中心 14樓之5",
        "telPre": "+886 2 ",
        "mobPre": "+886 912-"
      }
    ]
  }
} /*P55_VOCAB_END*/;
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

function createDrawBag(rng, items) {
  let bag = [];
  let idx = 0;
  return function drawNext() {
    if (idx >= bag.length) {
      bag = shuffleWithRng(rng, items);
      idx = 0;
    }
    return bag[idx++];
  };
}

const P55_HEADS_HIGH_SET = new Set([
  "director", "officer", "president", "chief", "head", "vp", "evp", "svp", "gm",
  "chairman", "chairwoman", "chairperson", "partner", "founder", "co-founder",
  "owner", "principal", "controller", "treasurer", "superintendent",
  "ceo", "coo", "cfo", "cto", "cio", "cmo", "cso", "cpo", "cro", "clo",
  "chro", "ciso", "cdo", "cco", "cao"
]);

function createEnTitleContext(rng, v) {
  const headsNonHigh = v.titleHeads.filter(h => !P55_HEADS_HIGH_SET.has(String(h).toLowerCase()));
  return {
    headsNonHigh,
    headAllDraw: createDrawBag(rng, v.titleHeads),
    headNonHighDraw: createDrawBag(rng, headsNonHigh),
    leadDraws: {
      lone: createDrawBag(rng, v.titleModClasses.lone),
      dict: createDrawBag(rng, v.titleModClasses.dict),
      func: createDrawBag(rng, v.titleModClasses.func),
      level: createDrawBag(rng, v.titleModClasses.level)
    },
    lastLead: ""
  };
}

function pickEnTitleClass(rng, weights, restrictToFuncLevel) {
  const r = rng();
  if (restrictToFuncLevel) {
    const total = weights.func + weights.level;
    return r < (weights.func / total) ? "func" : "level";
  }
  if (r < weights.lone) return "lone";
  if (r < weights.lone + weights.dict) return "dict";
  if (r < weights.lone + weights.dict + weights.func) return "func";
  return "level";
}

function buildSingleTitle(rng, lang, excludeText, enTitleCtx, restrictToFuncLevel) {
  const v = S53_VOCAB[lang];
  if (lang === "en") {
    const headsNonHigh = enTitleCtx
      ? enTitleCtx.headsNonHigh
      : v.titleHeads.filter(h => !P55_HEADS_HIGH_SET.has(String(h).toLowerCase()));
    const lastLead = enTitleCtx ? enTitleCtx.lastLead : "";
    for (let tries = 0; tries < 20; tries++) {
      const modClass = pickEnTitleClass(rng, v.titleModWeights, restrictToFuncLevel);
      let head;
      if (modClass === "dict") {
        head = "Manager";
      } else if (modClass === "lone") {
        head = enTitleCtx ? enTitleCtx.headNonHighDraw() : pickFrom(rng, headsNonHigh);
      } else {
        head = enTitleCtx ? enTitleCtx.headAllDraw() : pickFrom(rng, v.titleHeads);
      }
      let mod = enTitleCtx ? enTitleCtx.leadDraws[modClass]() : pickFrom(rng, v.titleModClasses[modClass]);
      if (enTitleCtx && mod === lastLead && v.titleModClasses[modClass].length > 1) {
        mod = enTitleCtx.leadDraws[modClass]();
      }
      const text = `${mod} ${head}`;
      if (text !== excludeText && mod !== lastLead) {
        if (enTitleCtx) enTitleCtx.lastLead = mod;
        return { text, mod, head, modClass, lead: mod };
      }
    }
    const allowedClasses = restrictToFuncLevel ? ["func", "level"] : ["lone", "dict", "func", "level"];
    for (const avoidRepeat of [true, false]) {
      for (const modClass of allowedClasses) {
        const mods = v.titleModClasses[modClass];
        const headPool = modClass === "dict" ? ["Manager"] : (modClass === "lone" ? headsNonHigh : v.titleHeads);
        for (const mod of mods) {
          if (avoidRepeat && mod === lastLead) continue;
          for (const head of headPool) {
            const text = `${mod} ${head}`;
            if (text !== excludeText) {
              if (enTitleCtx) enTitleCtx.lastLead = mod;
              return { text, mod, head, modClass, lead: mod };
            }
          }
        }
      }
    }
    throw new Error("en buildSingleTitle 无法避开 excludeText");
  }
  for (let tries = 0; tries < 20; tries++) {
    const mod = pickFrom(rng, v.titleModifiers);
    const head = pickFrom(rng, v.titleHeads);
    const text = `${mod}${head}`;
    if (text !== excludeText) {
      return { text, mod, head };
    }
  }
  for (const mod of v.titleModifiers) {
    for (const head of v.titleHeads) {
      const text = `${mod}${head}`;
      if (text !== excludeText) {
        return { text, mod, head };
      }
    }
  }
  throw new Error(`${lang} buildSingleTitle 无法避开 excludeText`);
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
      throw new Error(`特征下限无法满足: k/${lang}/${feat}`);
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
    const enTitleCtx = lang === "en" ? createEnTitleContext(rng, v) : null;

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

      const ti1 = buildSingleTitle(rng, lang, "", enTitleCtx, features.includes("dept_title_one_line"));
      let ti2 = null;
      if (features.includes("multi_title")) {
        ti2 = buildSingleTitle(rng, lang, ti1.text, enTitleCtx, false);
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
        origin: "s53k",
        expected,
        render,
        _meta: {
          deptMod: deptMeta ? deptMeta.mod : "",
          deptHead: deptMeta ? deptMeta.head : "",
          titleMods: ti2 ? [ti1.mod, ti2.mod] : [ti1.mod],
          titleHeads: ti2 ? [ti1.head, ti2.head] : [ti1.head],
          titleModClass: ti2 ? [ti1.modClass || "", ti2.modClass || ""] : [ti1.modClass || ""],
          titleLead: ti2 ? [ti1.lead || "", ti2.lead || ""] : [ti1.lead || ""]
        }
      });
    }
  }
  return splitList;
}

function build600Cases() {
  const usedPairs = new Set();
  const kCases = buildSplitCases("k", S53_SEEDS.k, usedPairs);

  const shuffleRng = createRng(S53_SEEDS.shuffle);
  const shuffled = shuffleWithRng(shuffleRng, kCases);

  return shuffled.map((item, idx) => {
    const id = "s53k_" + String(idx + 1).padStart(4, "0");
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
    // 双角斜切几何装饰 + 内框 + 底栏（s53k 中全库照常参与轮转）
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
    byLangSet[c.lang] = byLangSet[c.lang] || { k: 0 };
    byLangSet[c.lang][c.set]++;

    byLangTemplate[c.lang] = byLangTemplate[c.lang] || {};
    byLangTemplate[c.lang][c.template_id] = (byLangTemplate[c.lang][c.template_id] || 0) + 1;

    byLangFeature[c.lang] = byLangFeature[c.lang] || {};
    for (const f of c.features) {
      byLangFeature[c.lang][f] = byLangFeature[c.lang][f] || { k: 0, total: 0 };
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
