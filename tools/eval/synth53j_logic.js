// P53j 合成名片生成器纯逻辑模块（不依赖 canvas，可在 Node require 或 vm 沙盒运行）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53j.js tools/eval/output/s53j
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53j.js tools/eval/output/s53j

const S53_SEEDS = {
  j: 5343,
  shuffle: 5344
};

const S53_LANGS = ["ja", "en", "zh-CN", "zh-TW"];
const S53_SETS = ["j"];
const S53_SET_QUOTAS = { j: 150 }; // 每语言 150，合计 600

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
const S53_VOCAB = /*P53M_VOCAB_BEGIN*/ {
  "ja": {
    "lastNames": [
      {
        "t": "秋山",
        "r": "akiyama"
      },
      {
        "t": "石田",
        "r": "ishida"
      },
      {
        "t": "上野",
        "r": "ueno"
      },
      {
        "t": "内山",
        "r": "uchiyama"
      },
      {
        "t": "江口",
        "r": "eguchi"
      },
      {
        "t": "大久保",
        "r": "okubo"
      },
      {
        "t": "大沢",
        "r": "osawa"
      },
      {
        "t": "大島",
        "r": "oshima"
      },
      {
        "t": "大橋",
        "r": "ohashi"
      },
      {
        "t": "岡崎",
        "r": "okazaki"
      },
      {
        "t": "尾崎",
        "r": "ozaki"
      },
      {
        "t": "小野",
        "r": "onodera"
      },
      {
        "t": "鎌田",
        "r": "kamata"
      },
      {
        "t": "上村",
        "r": "kamimura"
      },
      {
        "t": "川崎",
        "r": "kawasaki"
      },
      {
        "t": "川島",
        "r": "kawashima"
      },
      {
        "t": "川村",
        "r": "kawamura"
      },
      {
        "t": "岸本",
        "r": "kishimoto"
      },
      {
        "t": "北川",
        "r": "kitagawa"
      },
      {
        "t": "久保田",
        "r": "kubota"
      },
      {
        "t": "黒木",
        "r": "kuroki"
      },
      {
        "t": "小泉",
        "r": "koizumi"
      },
      {
        "t": "小西",
        "r": "konishi"
      },
      {
        "t": "小松",
        "r": "komatsu"
      },
      {
        "t": "坂井",
        "r": "sakai"
      },
      {
        "t": "佐久間",
        "r": "sakuma"
      },
      {
        "t": "桜井",
        "r": "sakurai"
      },
      {
        "t": "塩田",
        "r": "shiota"
      },
      {
        "t": "渋谷",
        "r": "shibuya"
      },
      {
        "t": "新谷",
        "r": "shintani"
      },
      {
        "t": "高松",
        "r": "takamatsu"
      },
      {
        "t": "高山",
        "r": "takayama"
      }
    ],
    "firstNames": [
      {
        "t": "蒼",
        "r": "aoi"
      },
      {
        "t": "茜",
        "r": "akane"
      },
      {
        "t": "彰",
        "r": "akiraho"
      },
      {
        "t": "朝子",
        "r": "asako"
      },
      {
        "t": "厚",
        "r": "atsushi"
      },
      {
        "t": "敦子",
        "r": "atsuko"
      },
      {
        "t": "彩子",
        "r": "ayako"
      },
      {
        "t": "歩",
        "r": "ayumu"
      },
      {
        "t": "一郎",
        "r": "ichiro"
      },
      {
        "t": "一樹",
        "r": "kazuki"
      },
      {
        "t": "一真",
        "r": "kazuma"
      },
      {
        "t": "一馬",
        "r": "kazumasa"
      },
      {
        "t": "英治",
        "r": "eiji"
      },
      {
        "t": "恵美",
        "r": "emi"
      },
      {
        "t": "絵里",
        "r": "eri"
      },
      {
        "t": "修",
        "r": "osamu"
      },
      {
        "t": "薫",
        "r": "kaoru"
      },
      {
        "t": "和夫",
        "r": "kazuo"
      },
      {
        "t": "佳奈",
        "r": "kana"
      },
      {
        "t": "花音",
        "r": "kanon"
      },
      {
        "t": "健太郎",
        "r": "kentaro"
      },
      {
        "t": "康太",
        "r": "kota"
      },
      {
        "t": "航平",
        "r": "kohei"
      },
      {
        "t": "耕平",
        "r": "koheik"
      },
      {
        "t": "心",
        "r": "kokoro"
      },
      {
        "t": "咲",
        "r": "saki"
      },
      {
        "t": "咲良",
        "r": "sakura"
      },
      {
        "t": "智",
        "r": "satoshi"
      },
      {
        "t": "里美",
        "r": "satomi"
      },
      {
        "t": "早苗",
        "r": "sanae"
      },
      {
        "t": "栞",
        "r": "shiori"
      },
      {
        "t": "茂",
        "r": "shigeru"
      }
    ],
    "companies": [
      {
        "base": "桜川精工",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Sakuragawa Precision Corp.",
        "domain": "sakuragawa-p.co.jp"
      },
      {
        "base": "青葉電設",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Aoba Electrics Inc.",
        "domain": "aoba-denki.co.jp"
      },
      {
        "base": "白樺物産",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Shirakaba Trading Ltd.",
        "domain": "shirakaba-tr.jp"
      },
      {
        "base": "緑風通信",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Ryokufu Telecom Inc.",
        "domain": "ryokufu-net.co.jp"
      },
      {
        "base": "楓原計測",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Kaedebara Instruments Co.",
        "domain": "kaedebara-ins.jp"
      },
      {
        "base": "潮風海運",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Shiokaze Marine Corp.",
        "domain": "shiokaze-mar.co.jp"
      },
      {
        "base": "朝霧製薬",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Asagiri Pharma Co.",
        "domain": "asagiri-ph.co.jp"
      },
      {
        "base": "千歳光学",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Chitose Optics Ltd.",
        "domain": "chitose-opt.co.jp"
      },
      {
        "base": "若葉建機",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Wakaba Machinery Inc.",
        "domain": "wakaba-mach.jp"
      },
      {
        "base": "澄川化学",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Sumikawa Chemical Co.",
        "domain": "sumikawa-chem.co.jp"
      },
      {
        "base": "紅葉情報",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Momiji Systems Corp.",
        "domain": "momiji-sys.co.jp"
      },
      {
        "base": "清流物流",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Seiryu Logistics Inc.",
        "domain": "seiryu-log.jp"
      },
      {
        "base": "明石工業",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Akashi Industrial Co.",
        "domain": "akashi-ind.co.jp"
      },
      {
        "base": "常盤建材",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Tokiwa Materials Ltd.",
        "domain": "tokiwa-mat.co.jp"
      },
      {
        "base": "松風重工",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Matsukaze Heavy Co.",
        "domain": "matsukaze-hvy.jp"
      },
      {
        "base": "高嶺金属",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Takamine Metals Corp.",
        "domain": "takamine-met.co.jp"
      },
      {
        "base": "水無月出版",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Minazuki Press Ltd.",
        "domain": "minazuki-prs.jp"
      },
      {
        "base": "五月女商事",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Saotome Commerce Co.",
        "domain": "saotome-com.co.jp"
      },
      {
        "base": "春日野紡績",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Kasugano Textiles Inc.",
        "domain": "kasugano-tex.jp"
      },
      {
        "base": "銀嶺食品",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Ginrei Foods Corp.",
        "domain": "ginrei-fds.co.jp"
      },
      {
        "base": "東雲航空",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Shinonome Air Co.",
        "domain": "shinonome-air.jp"
      },
      {
        "base": "花月園芸",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Kagetsu Horticulture Co.",
        "domain": "kagetsu-hr.co.jp"
      }
    ],
    "deptModifiers": [
      "商品開発",
      "海外事業",
      "生産管理",
      "調達購買",
      "人事労務",
      "新規開拓",
      "設計監理",
      "研究推進",
      "販売促進",
      "業務改善",
      "内部監査",
      "環境対策"
    ],
    "deptHeads": [
      "企画部",
      "技術部",
      "対策室",
      "事務局",
      "研究所",
      "実験室",
      "事業所"
    ],
    "titleModifiers": [
      "総括",
      "筆頭",
      "専務",
      "上級",
      "初級",
      "一般",
      "心得",
      "研修"
    ],
    "titleHeads": [
      "主事",
      "監事",
      "局長",
      "支店長",
      "支社長",
      "工場長",
      "事業部長",
      "社長",
      "副社長"
    ],
    "bilingualTitles": [
      "Project Director",
      "Principal Architect",
      "General Counsel",
      "Strategy Advisor",
      "Quality Lead",
      "Product Specialist",
      "Regional Coordinator",
      "Chief Researcher",
      "Design Supervisor",
      "Finance Controller"
    ],
    "slogans": [
      "誠実と信頼のものづくり",
      "地域とともに歩む企業",
      "品質第一の精密加工",
      "暮らしを支える社会基盤",
      "挑戦し続ける創造集団",
      "安心と安全を届ける"
    ],
    "addresses": [
      {
        "line1": "東京都千代田区丸の内2-4-1",
        "line2": "丸の内ビルディング 14F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "東京都新宿区西新宿2-1-1",
        "line2": "新宿三井ビル 18F",
        "telPre": "03-",
        "mobPre": "070-"
      },
      {
        "line1": "東京都渋谷区道玄坂1-12-1",
        "line2": "渋谷マークシティ 9F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "東京都中央区日本橋1-4-1",
        "line2": "コレド日本橋 11F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "東京都品川区大崎1-11-2",
        "line2": "ゲートシティ大崎 7F",
        "telPre": "03-",
        "mobPre": "070-"
      },
      {
        "line1": "東京都豊島区東池袋3-1-1",
        "line2": "サンシャイン60 19F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "東京都江東区豊洲3-2-20",
        "line2": "豊洲フロント 6F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "東京都文京区本郷3-14-11",
        "line2": "日平本郷ビル 4F",
        "telPre": "03-",
        "mobPre": "070-"
      },
      {
        "line1": "東京都台東区上野4-8-6",
        "line2": "プラザUビル 5F",
        "telPre": "03-",
        "mobPre": "090-"
      }
    ]
  },
  "en": {
    "lastNames": [
      "Ackerman",
      "Adair",
      "Adamson",
      "Addison",
      "Adler",
      "Aiken",
      "Albers",
      "Albright",
      "Alden",
      "Alford",
      "Allard",
      "Alston",
      "Alvarez",
      "Ambrose",
      "Andersen",
      "Appleby",
      "Archer",
      "Arden",
      "Ashby",
      "Atkins",
      "Atkinson",
      "Atwood",
      "Avery",
      "Ayers",
      "Babcock",
      "Backus",
      "Bacon",
      "Badger",
      "Bagley",
      "Baird",
      "Ballard",
      "Bancroft"
    ],
    "firstNames": [
      "Adelaide",
      "Agatha",
      "Agnes",
      "Aidan",
      "Aileen",
      "Alberta",
      "Alexa",
      "Alexandra",
      "Alfred",
      "Allan",
      "Allison",
      "Alma",
      "Alton",
      "Alvin",
      "Amanda",
      "Amos",
      "Amy",
      "Andrea",
      "Angelica",
      "Anita",
      "Ann",
      "Annabel",
      "Anne",
      "Annette",
      "Annie",
      "Antonia",
      "April",
      "Archer",
      "Archie",
      "Ariana",
      "Ariel",
      "Arlene"
    ],
    "middleInitials": [
      "B.C.",
      "B.D.",
      "B.F.",
      "B.G.",
      "B.H.",
      "B.L.",
      "B.M.",
      "B.N.",
      "B.P.",
      "B.R.",
      "B.S.",
      "B.T.",
      "B.W."
    ],
    "companies": [
      {
        "base": "Alderbrook",
        "suffix": "Inc.",
        "domain": "alderbrook.com"
      },
      {
        "base": "Amberstone",
        "suffix": "Corp.",
        "domain": "amberstone.io"
      },
      {
        "base": "Anchorpoint",
        "suffix": "LLC",
        "domain": "anchorpoint.net"
      },
      {
        "base": "Applegate",
        "suffix": "Ltd.",
        "domain": "applegate.co"
      },
      {
        "base": "Arborfield",
        "suffix": "Group",
        "domain": "arborfield.org"
      },
      {
        "base": "Archway",
        "suffix": "Partners",
        "domain": "archwayp.com"
      },
      {
        "base": "Ashwood",
        "suffix": "Labs",
        "domain": "ashwoodlabs.com"
      },
      {
        "base": "Aspenridge",
        "suffix": "Inc.",
        "domain": "aspenridge.co"
      },
      {
        "base": "Auburn",
        "suffix": "Systems",
        "domain": "auburnsys.com"
      },
      {
        "base": "Bainbridge",
        "suffix": "Corp.",
        "domain": "bainbridgec.com"
      },
      {
        "base": "Barrowdale",
        "suffix": "LLC",
        "domain": "barrowdale.io"
      },
      {
        "base": "Baycrest",
        "suffix": "Ltd.",
        "domain": "baycrest.co.uk"
      },
      {
        "base": "Beaconhill",
        "suffix": "Group",
        "domain": "beaconhillg.com"
      },
      {
        "base": "Bearcreek",
        "suffix": "Partners",
        "domain": "bearcreekp.com"
      },
      {
        "base": "Bellwood",
        "suffix": "Inc.",
        "domain": "bellwoodinc.com"
      },
      {
        "base": "Birchfield",
        "suffix": "Corp.",
        "domain": "birchfield.org"
      },
      {
        "base": "Blackthorn",
        "suffix": "Labs",
        "domain": "blackthornl.com"
      },
      {
        "base": "Bluewater",
        "suffix": "LLC",
        "domain": "bluewaterllc.net"
      },
      {
        "base": "Boxwood",
        "suffix": "Ltd.",
        "domain": "boxwoodltd.co"
      },
      {
        "base": "Briarcliff",
        "suffix": "Group",
        "domain": "briarcliffg.com"
      },
      {
        "base": "Brightmoor",
        "suffix": "Inc.",
        "domain": "brightmoor.io"
      },
      {
        "base": "Broadmeadow",
        "suffix": "Corp.",
        "domain": "broadmeadow.com"
      }
    ],
    "deptModifiers": [
      "Aerospace",
      "Agritech",
      "Acoustic",
      "Analytical",
      "Applied",
      "Archival",
      "Assembly",
      "Audio",
      "Automotive",
      "Behavioral",
      "Biomedical",
      "Broadcast"
    ],
    "deptHeads": [
      "Service",
      "Sector",
      "Council",
      "Board",
      "Workshop",
      "Labs",
      "Squad"
    ],
    "titleModClasses": {
      "func": [
        "Recruiting",
        "Talent",
        "Facilities",
        "Infrastructure",
        "Cloud",
        "Integration",
        "Release",
        "Claims",
        "Billing",
        "Credit",
        "Tax",
        "Legal",
        "Editorial",
        "Events",
        "Merchandising",
        "Fulfillment"
      ],
      "level": [
        "Local",
        "District",
        "Zone",
        "Sector",
        "Vice",
        "Honorary",
        "Emeritus",
        "Premier",
        "Prime",
        "First",
        "Second",
        "Third"
      ]
    },
    "slogans": [
      "Built for lasting reliability",
      "Precision in every detail",
      "Practical solutions daily",
      "Trusted engineering partners",
      "Steady progress forward",
      "Clarity through craftsmanship"
    ],
    "addresses": [
      {
        "line1": "350 Fifth Avenue, Suite 2400",
        "line2": "New York, NY 10118",
        "telPre": "+1 212 555 ",
        "mobPre": "+1 917 555 "
      },
      {
        "line1": "233 S Wacker Drive, Fl 18",
        "line2": "Chicago, IL 60606",
        "telPre": "+1 312 555 ",
        "mobPre": "+1 773 555 "
      },
      {
        "line1": "555 California St, Ste 1200",
        "line2": "San Francisco, CA 94104",
        "telPre": "+1 415 555 ",
        "mobPre": "+1 650 555 "
      },
      {
        "line1": "800 Boylston Street, Fl 14",
        "line2": "Boston, MA 02199",
        "telPre": "+1 617 555 ",
        "mobPre": "+1 857 555 "
      },
      {
        "line1": "1201 Third Avenue, Ste 900",
        "line2": "Seattle, WA 98101",
        "telPre": "+1 206 555 ",
        "mobPre": "+1 425 555 "
      },
      {
        "line1": "600 Congress Ave, Ste 1100",
        "line2": "Austin, TX 78701",
        "telPre": "+1 512 555 ",
        "mobPre": "+1 737 555 "
      },
      {
        "line1": "100 Peachtree St, Ste 1600",
        "line2": "Atlanta, GA 30303",
        "telPre": "+1 404 555 ",
        "mobPre": "+1 678 555 "
      },
      {
        "line1": "1700 Lincoln St, Ste 2100",
        "line2": "Denver, CO 80203",
        "telPre": "+1 303 555 ",
        "mobPre": "+1 720 555 "
      },
      {
        "line1": "200 S Biscayne Blvd, Fl 19",
        "line2": "Miami, FL 33131",
        "telPre": "+1 305 555 ",
        "mobPre": "+1 786 555 "
      }
    ],
    "headsNew": [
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
    "headsOld": [
      "Accountant",
      "Attorney",
      "Recruiter",
      "Programmer",
      "Secretary",
      "Chairman",
      "Chairwoman",
      "Chairperson",
      "Owner",
      "Founder",
      "Co-Founder",
      "Instructor",
      "Professor",
      "Lecturer",
      "Physician",
      "Treasurer",
      "Practitioner"
    ],
    "titleHeads": [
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
      "Foreman",
      "Accountant",
      "Attorney",
      "Recruiter",
      "Programmer",
      "Secretary",
      "Chairman",
      "Chairwoman",
      "Chairperson",
      "Owner",
      "Founder",
      "Co-Founder",
      "Instructor",
      "Professor",
      "Lecturer",
      "Physician",
      "Treasurer",
      "Practitioner"
    ],
    "titleModWeights": {
      "func": 0.34,
      "level": 0.33,
      "none": 0.33
    },
    "noneBlockedHeads": [
      "Facilitator",
      "Estimator",
      "Curator",
      "Registrar",
      "Archivist",
      "Dispatcher",
      "Surveyor"
    ],
    "titleModifiers": [
      "Recruiting",
      "Talent",
      "Facilities",
      "Infrastructure",
      "Cloud",
      "Integration",
      "Release",
      "Claims",
      "Billing",
      "Credit",
      "Tax",
      "Legal",
      "Editorial",
      "Events",
      "Merchandising",
      "Fulfillment",
      "Local",
      "District",
      "Zone",
      "Sector",
      "Vice",
      "Honorary",
      "Emeritus",
      "Premier",
      "Prime",
      "First",
      "Second",
      "Third"
    ]
  },
  "zh-CN": {
    "lastNames": [
      {
        "t": "敖",
        "r": "ao"
      },
      {
        "t": "包",
        "r": "bao"
      },
      {
        "t": "边",
        "r": "bian"
      },
      {
        "t": "卞",
        "r": "bian2"
      },
      {
        "t": "岑",
        "r": "cen"
      },
      {
        "t": "车",
        "r": "che"
      },
      {
        "t": "成",
        "r": "cheng"
      },
      {
        "t": "池",
        "r": "chi"
      },
      {
        "t": "褚",
        "r": "chu"
      },
      {
        "t": "费",
        "r": "fei"
      },
      {
        "t": "关",
        "r": "guan"
      },
      {
        "t": "华",
        "r": "hua"
      },
      {
        "t": "姬",
        "r": "ji"
      },
      {
        "t": "简",
        "r": "jian"
      },
      {
        "t": "郎",
        "r": "lang"
      },
      {
        "t": "连",
        "r": "lian"
      },
      {
        "t": "娄",
        "r": "lou"
      },
      {
        "t": "米",
        "r": "mi"
      },
      {
        "t": "闵",
        "r": "min"
      },
      {
        "t": "穆",
        "r": "mu"
      },
      {
        "t": "宁",
        "r": "ning"
      },
      {
        "t": "欧",
        "r": "ou"
      },
      {
        "t": "全",
        "r": "quan"
      },
      {
        "t": "饶",
        "r": "rao"
      },
      {
        "t": "沙",
        "r": "sha"
      },
      {
        "t": "单",
        "r": "shan"
      },
      {
        "t": "商",
        "r": "shang"
      },
      {
        "t": "司",
        "r": "si"
      },
      {
        "t": "卫",
        "r": "wei2"
      },
      {
        "t": "肖",
        "r": "xiao"
      },
      {
        "t": "应",
        "r": "ying"
      },
      {
        "t": "左",
        "r": "zuo"
      }
    ],
    "firstNames": [
      {
        "t": "安平",
        "r": "anping"
      },
      {
        "t": "宝柱",
        "r": "baozhu"
      },
      {
        "t": "倍宁",
        "r": "beining"
      },
      {
        "t": "冰洁",
        "r": "bingjie"
      },
      {
        "t": "博涛",
        "r": "botao"
      },
      {
        "t": "灿阳",
        "r": "canyang"
      },
      {
        "t": "超然",
        "r": "chaoran"
      },
      {
        "t": "晨曦",
        "r": "chenxi"
      },
      {
        "t": "晨阳",
        "r": "chenyang"
      },
      {
        "t": "成林",
        "r": "chenglin"
      },
      {
        "t": "春光",
        "r": "chunguang"
      },
      {
        "t": "春燕",
        "r": "chunyan"
      },
      {
        "t": "聪颖",
        "r": "congying"
      },
      {
        "t": "翠华",
        "r": "cuihua"
      },
      {
        "t": "达明",
        "r": "daming"
      },
      {
        "t": "大鹏",
        "r": "dapeng"
      },
      {
        "t": "丹丹",
        "r": "dandan"
      },
      {
        "t": "东升",
        "r": "dongsheng"
      },
      {
        "t": "冬梅",
        "r": "dongmei"
      },
      {
        "t": "冬雪",
        "r": "dongxue"
      },
      {
        "t": "凡凡",
        "r": "fanfan"
      },
      {
        "t": "芳芳",
        "r": "fangfang"
      },
      {
        "t": "芳菲",
        "r": "fangfei"
      },
      {
        "t": "飞翔",
        "r": "feixiang"
      },
      {
        "t": "飞燕",
        "r": "feiyan"
      },
      {
        "t": "丰收",
        "r": "fengshou"
      },
      {
        "t": "风华",
        "r": "fenghua"
      },
      {
        "t": "峰峰",
        "r": "fengfeng"
      },
      {
        "t": "刚强",
        "r": "gangqiang"
      },
      {
        "t": "光明",
        "r": "guangming"
      },
      {
        "t": "广平",
        "r": "guangping"
      },
      {
        "t": "桂芳",
        "r": "guifang"
      }
    ],
    "enFirstNames": [
      "Amanda",
      "Amy",
      "Ashley",
      "Betty",
      "Carol",
      "Chris",
      "Christina",
      "Deborah",
      "Diane",
      "Frances",
      "Harold",
      "Jane",
      "Janet",
      "Abraham"
    ],
    "companies": [
      {
        "base": "松柏测控",
        "suffix": "科技有限公司",
        "en": "Songbai Controls Tech",
        "domain": "songbai-ctrl.cn"
      },
      {
        "base": "青杉智能",
        "suffix": "科技有限公司",
        "en": "Qingshan Smart Systems",
        "domain": "qingshan-ai.cn"
      },
      {
        "base": "翠竹软件",
        "suffix": "有限公司",
        "en": "Cuizhu Software Ltd.",
        "domain": "cuizhu-soft.cn"
      },
      {
        "base": "锦江电子",
        "suffix": "股份有限公司",
        "en": "Jinjiang Electronics Co.",
        "domain": "jinjiang-el.cn"
      },
      {
        "base": "白鹭环境",
        "suffix": "工程有限公司",
        "en": "Bailu Eco Engineering",
        "domain": "bailu-eco.cn"
      },
      {
        "base": "赤壁材料",
        "suffix": "科技有限公司",
        "en": "Chibi Materials Tech",
        "domain": "chibi-mat.cn"
      },
      {
        "base": "丹桂生物",
        "suffix": "医药有限公司",
        "en": "Dangui BioPharma Co.",
        "domain": "dangui-bio.cn"
      },
      {
        "base": "飞鸿仪器",
        "suffix": "制造有限公司",
        "en": "Feihong Instruments Mfg",
        "domain": "feihong-ins.cn"
      },
      {
        "base": "古井机械",
        "suffix": "设备有限公司",
        "en": "Gujing Machinery Co.",
        "domain": "gujing-mach.cn"
      },
      {
        "base": "寒梅光学",
        "suffix": "技术有限公司",
        "en": "Hanmei Optics Tech",
        "domain": "hanmei-opt.cn"
      },
      {
        "base": "嘉陵物流",
        "suffix": "供应链有限公司",
        "en": "Jialing Supply Chain",
        "domain": "jialing-log.cn"
      },
      {
        "base": "金沙能源",
        "suffix": "开发有限公司",
        "en": "Jinsha Energy Dev Co.",
        "domain": "jinsha-eng.cn"
      },
      {
        "base": "兰溪纺织",
        "suffix": "实业有限公司",
        "en": "Lanxi Textile Group",
        "domain": "lanxi-tex.cn"
      },
      {
        "base": "灵岩建筑",
        "suffix": "设计有限公司",
        "en": "Lingyan Architects Ltd.",
        "domain": "lingyan-ar.cn"
      },
      {
        "base": "龙泉化工",
        "suffix": "科技有限公司",
        "en": "Longquan Chemical Tech",
        "domain": "longquan-ch.cn"
      },
      {
        "base": "梅岭食品",
        "suffix": "有限公司",
        "en": "Meiling Foods Co.",
        "domain": "meiling-fd.cn"
      },
      {
        "base": "南湖信息",
        "suffix": "网络有限公司",
        "en": "Nanhu Info Network",
        "domain": "nanhu-net.cn"
      },
      {
        "base": "平湖自动化",
        "suffix": "有限公司",
        "en": "Pinghu Automation Co.",
        "domain": "pinghu-auto.cn"
      },
      {
        "base": "千岛医疗",
        "suffix": "器械有限公司",
        "en": "Qiandao Medical Devices",
        "domain": "qiandao-md.cn"
      },
      {
        "base": "秋水数据",
        "suffix": "服务有限公司",
        "en": "Qiushui Data Services",
        "domain": "qiushui-dt.cn"
      },
      {
        "base": "三峡电力",
        "suffix": "技术有限公司",
        "en": "Sanxia Power Tech Co.",
        "domain": "sanxia-pw.cn"
      },
      {
        "base": "石林矿业",
        "suffix": "集团有限公司",
        "en": "Shilin Mining Group",
        "domain": "shilin-mn.cn"
      }
    ],
    "deptModifiers": [
      "基础研发",
      "行业方案",
      "大客户",
      "国际业务",
      "品控测试",
      "组织人才",
      "资金预算",
      "品牌公关",
      "售后支持",
      "数据平台",
      "安全运维",
      "市场洞察"
    ],
    "deptHeads": [
      "单元",
      "总部",
      "推进办",
      "策划部",
      "销售部",
      "技术部",
      "统筹部"
    ],
    "titleModifiers": [
      "专职",
      "初级",
      "普通",
      "华东",
      "华南",
      "华北",
      "西南",
      "西北"
    ],
    "titleHeads": [
      "律师",
      "编辑",
      "记者",
      "摄影师",
      "翻译",
      "培训师",
      "讲师",
      "教授",
      "医生"
    ],
    "bilingualTitles": [
      "Engineering Lead",
      "Systems Architect",
      "Finance Controller",
      "Research Scientist",
      "Marketing Strategist",
      "Supply Chain Manager",
      "Regional Supervisor",
      "Technical Consultant",
      "Talent Recruiter"
    ],
    "slogans": [
      "精工品质筑就信赖",
      "以科技赋能实体产业",
      "稳健经营服务社会",
      "创新驱动绿色发展",
      "用心连接每一份价值",
      "专业高效共赢未来"
    ],
    "addresses": [
      {
        "line1": "北京市东城区王府井大街138号",
        "line2": "新东安广场 6层",
        "telPre": "010-",
        "mobPre": "+86 137 "
      },
      {
        "line1": "北京市朝阳区酒仙桥路14号",
        "line2": "兆维工业园B座 4层",
        "telPre": "010-",
        "mobPre": "+86 186 "
      },
      {
        "line1": "北京市海淀区知春路63号",
        "line2": "中国卫星大厦 12层",
        "telPre": "010-",
        "mobPre": "+86 188 "
      },
      {
        "line1": "北京市朝阳区望京街10号",
        "line2": "望京SOHO塔1 15层",
        "telPre": "010-",
        "mobPre": "+86 135 "
      },
      {
        "line1": "上海市浦东新区陆家嘴环路166号",
        "line2": "未来资产大厦 22层",
        "telPre": "021-",
        "mobPre": "+86 138 "
      },
      {
        "line1": "上海市黄浦区淮海中路300号",
        "line2": "香港新世界大厦 14层",
        "telPre": "021-",
        "mobPre": "+86 136 "
      },
      {
        "line1": "上海市徐汇区漕溪北路18号",
        "line2": "实业大厦 10层",
        "telPre": "021-",
        "mobPre": "+86 137 "
      },
      {
        "line1": "上海市杨浦区淞沪路290号",
        "line2": "创智天地广场 7层",
        "telPre": "021-",
        "mobPre": "+86 186 "
      },
      {
        "line1": "上海市虹口区东大名路501号",
        "line2": "白玉兰广场 24层",
        "telPre": "021-",
        "mobPre": "+86 188 "
      }
    ]
  },
  "zh-TW": {
    "lastNames": [
      {
        "t": "黃埔",
        "r": "huangpu"
      },
      {
        "t": "左",
        "r": "tso"
      },
      {
        "t": "龍",
        "r": "lung"
      },
      {
        "t": "包",
        "r": "pao"
      },
      {
        "t": "齊",
        "r": "chi3"
      },
      {
        "t": "甘",
        "r": "kan"
      },
      {
        "t": "龐",
        "r": "pang"
      },
      {
        "t": "邊",
        "r": "pien"
      },
      {
        "t": "穆",
        "r": "mu"
      },
      {
        "t": "商",
        "r": "shang"
      },
      {
        "t": "魯",
        "r": "lu5"
      },
      {
        "t": "車",
        "r": "che"
      },
      {
        "t": "池",
        "r": "chih"
      },
      {
        "t": "褚",
        "r": "chu4"
      },
      {
        "t": "竇",
        "r": "tou"
      },
      {
        "t": "全",
        "r": "chuan"
      },
      {
        "t": "沙",
        "r": "sha"
      },
      {
        "t": "單",
        "r": "shan"
      },
      {
        "t": "應",
        "r": "ying"
      },
      {
        "t": "歐陽",
        "r": "ouyang"
      },
      {
        "t": "司徒",
        "r": "szutu"
      },
      {
        "t": "諸葛",
        "r": "chuko"
      },
      {
        "t": "司馬",
        "r": "szuma"
      },
      {
        "t": "東方",
        "r": "tungfang"
      },
      {
        "t": "拓跋",
        "r": "topa"
      },
      {
        "t": "宗政",
        "r": "tsungcheng"
      },
      {
        "t": "公孫",
        "r": "kungsun"
      },
      {
        "t": "仲孫",
        "r": "chungsun"
      },
      {
        "t": "軒轅",
        "r": "hsuanyuan"
      },
      {
        "t": "左丘",
        "r": "tsochiu"
      },
      {
        "t": "敖",
        "r": "ao"
      },
      {
        "t": "班",
        "r": "ban"
      }
    ],
    "firstNames": [
      {
        "t": "文華",
        "r": "wenhua"
      },
      {
        "t": "正偉",
        "r": "chengwei"
      },
      {
        "t": "宏偉",
        "r": "hungwei"
      },
      {
        "t": "韋廷",
        "r": "weiting"
      },
      {
        "t": "品叡",
        "r": "pinjui"
      },
      {
        "t": "睿恩",
        "r": "juien"
      },
      {
        "t": "凱翔",
        "r": "kaihsiang"
      },
      {
        "t": "建志",
        "r": "chienchih"
      },
      {
        "t": "益誠",
        "r": "yicheng"
      },
      {
        "t": "皓宇",
        "r": "haoyu"
      },
      {
        "t": "柏諺",
        "r": "poyen"
      },
      {
        "t": "振豪",
        "r": "chenhao"
      },
      {
        "t": "敬堯",
        "r": "chingyao"
      },
      {
        "t": "嘉宏",
        "r": "chiahung"
      },
      {
        "t": "清源",
        "r": "chingyuan"
      },
      {
        "t": "榮華",
        "r": "junghua"
      },
      {
        "t": "忠憲",
        "r": "chunghsien"
      },
      {
        "t": "進財",
        "r": "chintsai"
      },
      {
        "t": "順發",
        "r": "shunfa"
      },
      {
        "t": "添丁",
        "r": "tienting"
      },
      {
        "t": "福氣",
        "r": "fuchi"
      },
      {
        "t": "金龍",
        "r": "chinlung"
      },
      {
        "t": "阿忠",
        "r": "achung"
      },
      {
        "t": "美惠",
        "r": "meihui"
      },
      {
        "t": "靜怡",
        "r": "chingi"
      },
      {
        "t": "鈺婷",
        "r": "yuting2"
      },
      {
        "t": "晨曦",
        "r": "chenhsi"
      },
      {
        "t": "芷若",
        "r": "chihjo"
      },
      {
        "t": "采潔",
        "r": "tsaichieh"
      },
      {
        "t": "樂樂",
        "r": "lele"
      },
      {
        "t": "孟潔",
        "r": "mengchieh"
      },
      {
        "t": "育菁",
        "r": "yuching"
      }
    ],
    "enFirstNames": [
      "Amanda",
      "Amy",
      "Ashley",
      "Betty",
      "Carol",
      "Chris",
      "Christina",
      "Deborah",
      "Diane",
      "Frances",
      "Harold",
      "Jane",
      "Janet",
      "Abraham"
    ],
    "companies": [
      {
        "base": "玉山光電",
        "suffix": "股份有限公司",
        "en": "Yushan Optronics Corp.",
        "domain": "yushan-op.tw"
      },
      {
        "base": "淡水精機",
        "suffix": "股份有限公司",
        "en": "Tamsui Machinery Co.",
        "domain": "tamsui-mc.tw"
      },
      {
        "base": "阿里山茶",
        "suffix": "業股份有限公司",
        "en": "Alishan Tea Group",
        "domain": "alishan-tea.tw"
      },
      {
        "base": "日月材料",
        "suffix": "科技有限公司",
        "en": "Riyue Materials Tech",
        "domain": "riyue-mat.tw"
      },
      {
        "base": "太魯閣",
        "suffix": "工程顧問有限公司",
        "en": "Taroko Consultants",
        "domain": "taroko-cs.tw"
      },
      {
        "base": "墾丁海洋",
        "suffix": "生物科技有限公司",
        "en": "Kenting Marine Bio",
        "domain": "kenting-mb.tw"
      },
      {
        "base": "陽明山",
        "suffix": "醫療儀器有限公司",
        "en": "Yangming MedTech",
        "domain": "yangming-mt.tw"
      },
      {
        "base": "大甲工藝",
        "suffix": "股份有限公司",
        "en": "Dajia Artisans Co.",
        "domain": "dajia-ar.tw"
      },
      {
        "base": "鹿港木器",
        "suffix": "製造有限公司",
        "en": "Lukang Woodcraft Ltd.",
        "domain": "lukang-wc.tw"
      },
      {
        "base": "北投陶瓷",
        "suffix": "工業有限公司",
        "en": "Beitou Ceramics Ind.",
        "domain": "beitou-cr.tw"
      },
      {
        "base": "九份礦業",
        "suffix": "實業有限公司",
        "en": "Jiufen Mining Works",
        "domain": "jiufen-mw.tw"
      },
      {
        "base": "平溪紙業",
        "suffix": "股份有限公司",
        "en": "Pingxi Paper Mills",
        "domain": "pingxi-pm.tw"
      },
      {
        "base": "瑞芳機械",
        "suffix": "股份有限公司",
        "en": "Ruifang Machines Co.",
        "domain": "ruifang-mc.tw"
      },
      {
        "base": "鶯歌窯業",
        "suffix": "股份有限公司",
        "en": "Yingge Kiln Works",
        "domain": "yingge-kw.tw"
      },
      {
        "base": "三峽藍染",
        "suffix": "紡織有限公司",
        "en": "Sanxia Indigo Mills",
        "domain": "sanxia-im.tw"
      },
      {
        "base": "大溪木藝",
        "suffix": "設計有限公司",
        "en": "Daxi Timber Design",
        "domain": "daxi-td.tw"
      },
      {
        "base": "內灣資訊",
        "suffix": "科技有限公司",
        "en": "Neiwan Info Tech",
        "domain": "neiwan-it.tw"
      },
      {
        "base": "北埔食品",
        "suffix": "股份有限公司",
        "en": "Beipu Provisions Co.",
        "domain": "beipu-pv.tw"
      },
      {
        "base": "南庄農業",
        "suffix": "科技股份有限公司",
        "en": "Nanzhuang AgriTech",
        "domain": "nanzhuang-at.tw"
      },
      {
        "base": "三義木雕",
        "suffix": "文創有限公司",
        "en": "Sanyi Heritage Craft",
        "domain": "sanyi-hc.tw"
      },
      {
        "base": "豐原精密",
        "suffix": "工具股份有限公司",
        "en": "Fengyuan Tooling Co.",
        "domain": "fengyuan-tl.tw"
      },
      {
        "base": "東勢果品",
        "suffix": "冷鏈有限公司",
        "en": "Dongshi ColdChain",
        "domain": "dongshi-cc.tw"
      }
    ],
    "deptModifiers": [
      "基礎技術",
      "企業方案",
      "商用業務",
      "品質檢驗",
      "製造營運",
      "採購運籌",
      "經營企劃",
      "人資發展",
      "法務智財",
      "品牌公關",
      "資訊架構",
      "資安防護"
    ],
    "deptHeads": [
      "單位",
      "總部",
      "推動室",
      "企劃部",
      "研發部",
      "業務部",
      "技術部"
    ],
    "titleModifiers": [
      "專任",
      "初級",
      "一般",
      "大區",
      "北區",
      "中區",
      "南區",
      "東區"
    ],
    "titleHeads": [
      "律師",
      "法務長",
      "主編",
      "記者",
      "攝影師",
      "譯者",
      "講師",
      "教授",
      "副教授"
    ],
    "bilingualTitles": [
      "Engineering Lead",
      "Systems Architect",
      "Finance Controller",
      "Research Scientist",
      "Marketing Strategist",
      "Supply Chain Manager",
      "Regional Supervisor",
      "Technical Consultant",
      "Talent Recruiter"
    ],
    "slogans": [
      "精密工藝成就信賴",
      "以科技連結產業未來",
      "專注細節追求卓越",
      "穩健經營深耕在地",
      "創新驅動永續發展",
      "用心守護每份託付"
    ],
    "addresses": [
      {
        "line1": "台北市信義區松仁路97號",
        "line2": "交易廣場二號 14樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 912 "
      },
      {
        "line1": "台北市中山區南京東路三段131號",
        "line2": "華航大樓 8樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 935 "
      },
      {
        "line1": "台北市松山區復興北路363號",
        "line2": "新光復興大樓 9樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 958 "
      },
      {
        "line1": "台北市內湖區瑞光路513巷22弄5號",
        "line2": "科學園區B棟 6樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 972 "
      },
      {
        "line1": "台北市南港區經貿二路188號",
        "line2": "中信金融園區 15樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 988 "
      },
      {
        "line1": "台北市中正區忠孝西路一段66號",
        "line2": "新光摩天大樓 22樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 912 "
      },
      {
        "line1": "台北市信義區基隆路一段333號",
        "line2": "國貿大樓 19樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 922 "
      },
      {
        "line1": "台北市大安區仁愛路四段296號",
        "line2": "國泰人壽大樓 12樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 935 "
      },
      {
        "line1": "台北市中山區民生東路三段156號",
        "line2": "宏泰金融大樓 10樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 958 "
      }
    ]
  }
} /*P53M_VOCAB_END*/;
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

function pickEnTitleClass(rng, weights) {
  const r = rng();
  if (r < weights.func) return "func";
  if (r < weights.func + weights.level) return "level";
  return "none";
}

function buildSingleTitle(rng, lang, excludeText, enHeadDraw) {
  const v = S53_VOCAB[lang];
  if (lang === "en") {
    const noneBlockedSet = new Set((v.noneBlockedHeads || []).map(h => String(h).toLowerCase()));
    const wFunc = v.titleModWeights.func;
    const wLevel = v.titleModWeights.level;
    const nonNoneTotal = wFunc + wLevel;
    for (let tries = 0; tries < 20; tries++) {
      let modClass = pickEnTitleClass(rng, v.titleModWeights);
      const head = enHeadDraw ? enHeadDraw() : pickFrom(rng, v.titleHeads);
      if (modClass === "none" && noneBlockedSet.has(String(head).toLowerCase())) {
        modClass = rng() < (wFunc / nonNoneTotal) ? "func" : "level";
      }
      const mod = modClass === "none" ? "" : pickFrom(rng, v.titleModClasses[modClass]);
      const text = mod ? `${mod} ${head}` : head;
      if (text !== excludeText) {
        return { text, mod, head, modClass };
      }
    }
    for (const modClass of ["func", "level", "none"]) {
      const mods = modClass === "none" ? [""] : v.titleModClasses[modClass];
      for (const mod of mods) {
        for (const head of v.titleHeads) {
          if (modClass === "none" && noneBlockedSet.has(String(head).toLowerCase())) continue;
          const text = mod ? `${mod} ${head}` : head;
          if (text !== excludeText) {
            return { text, mod, head, modClass };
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
      throw new Error(`特征下限无法满足: j/${lang}/${feat}`);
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
    const enHeadDraw = lang === "en" ? createDrawBag(rng, v.titleHeads) : null;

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

      const ti1 = buildSingleTitle(rng, lang, "", enHeadDraw);
      let ti2 = null;
      if (features.includes("multi_title")) {
        ti2 = buildSingleTitle(rng, lang, ti1.text, enHeadDraw);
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
        origin: "s53j",
        expected,
        render,
        _meta: {
          deptMod: deptMeta ? deptMeta.mod : "",
          deptHead: deptMeta ? deptMeta.head : "",
          titleMods: ti2 ? [ti1.mod, ti2.mod] : [ti1.mod],
          titleHeads: ti2 ? [ti1.head, ti2.head] : [ti1.head],
          titleModClass: ti2 ? [ti1.modClass || "", ti2.modClass || ""] : [ti1.modClass || ""]
        }
      });
    }
  }
  return splitList;
}

function build600Cases() {
  const usedPairs = new Set();
  const jCases = buildSplitCases("j", S53_SEEDS.j, usedPairs);

  const shuffleRng = createRng(S53_SEEDS.shuffle);
  const shuffled = shuffleWithRng(shuffleRng, jCases);

  return shuffled.map((item, idx) => {
    const id = "s53j_" + String(idx + 1).padStart(4, "0");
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
    // 双角斜切几何装饰 + 内框 + 底栏（s53j 中全库照常参与轮转）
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
    byLangSet[c.lang] = byLangSet[c.lang] || { j: 0 };
    byLangSet[c.lang][c.set]++;

    byLangTemplate[c.lang] = byLangTemplate[c.lang] || {};
    byLangTemplate[c.lang][c.template_id] = (byLangTemplate[c.lang][c.template_id] || 0) + 1;

    byLangFeature[c.lang] = byLangFeature[c.lang] || {};
    for (const f of c.features) {
      byLangFeature[c.lang][f] = byLangFeature[c.lang][f] || { j: 0, total: 0 };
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
