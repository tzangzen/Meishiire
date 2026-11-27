// P55 (s53k) 候选词池（自编超量候选，经 p55_filter.js 过滤后内联写入 synth53k_logic.js）

const JA_LAST_NAMES = [
  { t: "浅野", r: "asano" }, { t: "荒木", r: "araki" }, { t: "飯塚", r: "iizuka" }, { t: "石黒", r: "ishiguro" },
  { t: "磯部", r: "isobe" }, { t: "市原", r: "ichihara" }, { t: "稲垣", r: "inagaki" }, { t: "岩崎", r: "iwasaki" },
  { t: "上原", r: "uehara" }, { t: "内山", r: "uchiyama" }, { t: "江藤", r: "eto" }, { t: "大石", r: "oishi" },
  { t: "大川", r: "okawa" }, { t: "大木", r: "oki" }, { t: "大杉", r: "osugi" }, { t: "大塚", r: "otsuka" },
  { t: "大西", r: "onishi" }, { t: "大野", r: "ono" }, { t: "大森", r: "omori" }, { t: "岡崎", r: "okazaki" },
  { t: "岡島", r: "okajima" }, { t: "岡部", r: "okabe" }, { t: "奥村", r: "okumura" }, { t: "尾崎", r: "ozaki" },
  { t: "落合", r: "ochiai" }, { t: "小野寺", r: "onodera" }, { t: "加賀", r: "kaga" }, { t: "片山", r: "katayama" },
  { t: "金子", r: "kaneko" }, { t: "亀井", r: "kamei" }, { t: "川口", r: "kawaguchi" }, { t: "川島", r: "kawashima" },
  { t: "河合", r: "kawai" }, { t: "河野", r: "kawano" }, { t: "菊地", r: "kikuchi" }, { t: "岸本", r: "kishimoto" },
  { t: "北川", r: "kitagawa" }, { t: "北島", r: "kitajima" }, { t: "北野", r: "kitano" }, { t: "木下", r: "kinoshita" },
  { t: "工藤", r: "kudo" }, { t: "熊谷", r: "kumagai" }, { t: "栗原", r: "kurihara" }, { t: "黒川", r: "kurokawa" },
  { t: "小池", r: "koike" }, { t: "小泉", r: "koizumi" }, { t: "小出", r: "koide" }, { t: "小坂", r: "kosaka" },
  { t: "小杉", r: "kosugi" }, { t: "小谷", r: "kotani" }, { t: "小西", r: "konishi" }, { t: "小松", r: "komatsu" },
  { t: "小宮", r: "komiya" }, { t: "近藤", r: "kondo" }, { t: "佐伯", r: "saeki" }, { t: "酒井", r: "sakai" },
  { t: "榊原", r: "sakakibara" }, { t: "坂上", r: "sakagami" }, { t: "坂口", r: "sakaguchi" }, { t: "坂田", r: "sakata" },
  { t: "桜井", r: "sakurai" }, { t: "笹川", r: "sasagawa" }, { t: "沢田", r: "sawada" }, { t: "塩田", r: "shiota" },
  { t: "柴崎", r: "shibasaki" }, { t: "島崎", r: "shimazaki" }, { t: "島津", r: "shimazu" }, { t: "白石", r: "shiraishi" },
  { t: "白川", r: "shirakawa" }, { t: "新谷", r: "shintani" }, { t: "杉浦", r: "sugiura" }, { t: "杉本", r: "sugimoto" },
  { t: "須藤", r: "sudo" }, { t: "関口", r: "sekiguchi" }, { t: "関根", r: "sekine" }, { t: "瀬戸", r: "seto" },
  { t: "園田", r: "sonoda" }, { t: "高木", r: "takagi" }, { t: "高島", r: "takashima" }, { t: "高杉", r: "takasugi" },
  { t: "高田", r: "takada" }, { t: "高野", r: "takano" }, { t: "高松", r: "takamatsu" }, { t: "高山", r: "takayama" },
  { t: "滝沢", r: "takizawa" }, { t: "竹内", r: "takeuchi" }, { t: "竹田", r: "takeda" }, { t: "武田", r: "takeda2" },
  { t: "立花", r: "tachibana" }, { t: "谷口", r: "taniguchi" }, { t: "塚本", r: "tsukamoto" }, { t: "辻本", r: "tsujimoto" },
  { t: "土田", r: "tsuchida" }, { t: "土屋", r: "tsuchiya" }, { t: "寺田", r: "terada" }, { t: "富田", r: "tomita" },
  { t: "豊田", r: "toyoda" }, { t: "鳥居", r: "torii" }, { t: "永井", r: "nagai" }, { t: "長井", r: "nagai2" },
  { t: "長尾", r: "nagao" }, { t: "長沢", r: "nagasawa" }, { t: "長島", r: "nagashima" }, { t: "永田", r: "nagata" },
  { t: "中原", r: "nakahara" }, { t: "中森", r: "nakamori" }, { t: "西岡", r: "nishioka" }, { t: "西川", r: "nishikawa" },
  { t: "西村", r: "nishimura" }, { t: "西山", r: "nishiyama" }, { t: "根本", r: "nemoto" }, { t: "野口", r: "noguchi" },
  { t: "野沢", r: "nozawa" }, { t: "野田", r: "noda" }, { t: "萩原", r: "hagiwara" }, { t: "長谷川", r: "hasegawa" },
  { t: "畠山", r: "hatakeyama" }, { t: "浜口", r: "hamaguchi" }, { t: "浜田", r: "hamada" }, { t: "早川", r: "hayakawa" },
  { t: "原田", r: "harada" }, { t: "東山", r: "higashiyama" }, { t: "日高", r: "hidaka" }, { t: "平井", r: "hirai" },
  { t: "平岡", r: "hiraoka" }, { t: "平田", r: "hirata" }, { t: "広瀬", r: "hirose" }, { t: "深沢", r: "fukasawa" },
  { t: "深田", r: "fukada" }, { t: "福井", r: "fukui" }, { t: "福田", r: "fukuda" }, { t: "藤井", r: "fujii" },
  { t: "藤岡", r: "fujioka" }, { t: "藤川", r: "fujikawa" }, { t: "藤沢", r: "fujisawa" }, { t: "藤本", r: "fujimoto" },
  { t: "古川", r: "furukawa" }, { t: "古田", r: "furuta" }, { t: "細川", r: "hosokawa" }, { t: "堀内", r: "horiuchi" },
  { t: "堀江", r: "horie" }, { t: "本間", r: "honma" }, { t: "牧野", r: "makino" }, { t: "増田", r: "masuda" },
  { t: "松浦", r: "matsuura" }, { t: "松尾", r: "matsuo" }, { t: "松岡", r: "matsuoka" }, { t: "松崎", r: "matsuzaki" },
  { t: "松下", r: "matsushita" }, { t: "松村", r: "matsumura" }, { t: "丸山", r: "maruyama" }, { t: "水野", r: "mizuno" },
  { t: "溝口", r: "mizoguchi" }, { t: "宮川", r: "miyagawa" }, { t: "宮崎", r: "miyazaki" }, { t: "宮下", r: "miyashita" },
  { t: "宮田", r: "miyata" }, { t: "宮本", r: "miyamoto" }, { t: "村井", r: "murai" }, { t: "村岡", r: "muraoka" },
  { t: "村上", r: "murakami" }, { t: "村松", r: "muramatsu" }, { t: "望月", r: "mochizuki" }, { t: "森川", r: "morikawa" },
  { t: "森下", r: "morishita" }, { t: "森田", r: "morita" }, { t: "森本", r: "morimoto" }, { t: "矢口", r: "yaguchi" },
  { t: "安井", r: "yasui" }, { t: "安田", r: "yasuda" }, { t: "安永", r: "yasunaga" }, { t: "柳沢", r: "yanagisawa" },
  { t: "山内", r: "yamauchi" }, { t: "山崎", r: "yamasaki" }, { t: "山城", r: "yamashiro" }, { t: "山田", r: "yamada" },
  { t: "山中", r: "yamanaka" }, { t: "山根", r: "yamane" }, { t: "横井", r: "yokoi" }, { t: "横山", r: "yokoyama" },
  { t: "吉川", r: "yoshikawa" }, { t: "吉沢", r: "yoshizawa" }, { t: "吉野", r: "yoshino" }, { t: "米田", r: "yoneda" },
  { t: "若林", r: "wakabayashi" }, { t: "脇坂", r: "wakisaka" }, { t: "和田", r: "wada" }, { t: "渡部", r: "watabe" },
  { t: "綿貫", r: "watanuki" }, { t: "榎本", r: "enomoto" }, { t: "柏木", r: "kashiwagi" }, { t: "倉田", r: "kurata" },
  { t: "志村", r: "shimura" }, { t: "曽根", r: "sone" }, { t: "鶴田", r: "tsuruta" }, { t: "萩本", r: "hagimoto" },
  { t: "水谷", r: "mizutani" }, { t: "向井", r: "mukai" }, { t: "矢野", r: "yano" }, { t: "湯浅", r: "yuasa" }
];

const JA_FIRST_NAMES = [
  { t: "彰宏", r: "akihiro" }, { t: "晃司", r: "koji" }, { t: "明彦", r: "akihiko" }, { t: "敦志", r: "atsushi" },
  { t: "彩香", r: "ayaka" }, { t: "彩乃", r: "ayano" }, { t: "郁夫", r: "ikuo" }, { t: "英介", r: "eisuke" },
  { t: "英樹", r: "hideki" }, { t: "悦子", r: "etsuko" }, { t: "恵美", r: "emi" }, { t: "恵理", r: "eri" },
  { t: "修平", r: "shuhei" }, { t: "一樹", r: "kazuki" }, { t: "一真", r: "kazuma" }, { t: "一彦", r: "kazuhiko" },
  { t: "克己", r: "katsumi" }, { t: "勝彦", r: "katsuhiko" }, { t: "佳代", r: "kayo" }, { t: "加奈", r: "kana" },
  { t: "貴史", r: "takashi" }, { t: "貴之", r: "takayuki" }, { t: "輝彦", r: "teruhiko" }, { t: "京子", r: "kyoko" },
  { t: "啓介", r: "keisuke" }, { t: "啓太", r: "keita" }, { t: "圭吾", r: "keigo" }, { t: "圭太", r: "keita2" },
  { t: "健一", r: "kenichi" }, { t: "健吾", r: "kengo" }, { t: "健司", r: "kenji" }, { t: "健太", r: "kenta" },
  { t: "憲一", r: "kenichi2" }, { t: "康介", r: "kosuke" }, { t: "康平", r: "kohei" }, { t: "浩二", r: "koji2" },
  { t: "浩之", r: "hiroyuki" }, { t: "晃一", r: "koichi" }, { t: "剛史", r: "tsuyoshi" }, { t: "聡美", r: "satomi" },
  { t: "沙織", r: "saori" }, { t: "紗季", r: "saki" }, { t: "志保", r: "shiho" }, { t: "茂樹", r: "shigeki" },
  { t: "繁雄", r: "shigeo" }, { t: "俊介", r: "shunsuke" }, { t: "俊輔", r: "shunsuke2" }, { t: "純一", r: "junichi" },
  { t: "純子", r: "junko" }, { t: "淳平", r: "junpei" }, { t: "祥平", r: "shohei" }, { t: "真一", r: "shinichi" },
  { t: "真司", r: "shinji" }, { t: "真由", r: "mayu" }, { t: "伸一", r: "shinichi2" }, { t: "伸介", r: "shinsuke" },
  { t: "信吾", r: "shingo" }, { t: "慎吾", r: "shingo2" }, { t: "慎也", r: "shinya" }, { t: "清志", r: "kiyoshi" },
  { t: "誠一", r: "seiichi" }, { t: "誠司", r: "seiji" }, { t: "千春", r: "chiharu" }, { t: "千尋", r: "chihiro" },
  { t: "宗一郎", r: "soichiro" }, { t: "大地", r: "daichi" }, { t: "大輔", r: "daisuke" }, { t: "拓真", r: "takuma" },
  { t: "拓哉", r: "takuya" }, { t: "琢磨", r: "takuma2" }, { t: "忠志", r: "tadashi" }, { t: "達也", r: "tatsuya" },
  { t: "千恵", r: "chie" }, { t: "智子", r: "tomoko" }, { t: "智也", r: "tomoya" }, { t: "鉄平", r: "teppei" },
  { t: "哲郎", r: "tetsuro" }, { t: "徹也", r: "tetsuya" }, { t: "直樹", r: "naoki" }, { t: "直人", r: "naoto" },
  { t: "直美", r: "naomi" }, { t: "菜々子", r: "nanako" }, { t: "仁志", r: "hitoshi" }, { t: "信彦", r: "nobuhiko" },
  { t: "典子", r: "noriko" }, { t: "晴彦", r: "haruhiko" }, { t: "春菜", r: "haruna" }, { t: "光彦", r: "mitsuhiko" },
  { t: "久美", r: "kumi" }, { t: "秀明", r: "hideaki" }, { t: "秀樹", r: "hideki2" }, { t: "秀典", r: "hidenori" },
  { t: "博之", r: "hiroyuki2" }, { t: "裕太", r: "yuta" }, { t: "裕美", r: "hiromi" }, { t: "宏樹", r: "hiroki" },
  { t: "広明", r: "hiroaki" }, { t: "文彦", r: "fumihiko" }, { t: "文雄", r: "fumio" }, { t: "正樹", r: "masaki" },
  { t: "正人", r: "masato" }, { t: "正彦", r: "masahiko" }, { t: "雅俊", r: "masatoshi" }, { t: "雅彦", r: "masahiko2" },
  { t: "真美", r: "mami" }, { t: "麻衣", r: "mai" }, { t: "美穂", r: "miho" }, { t: "美咲", r: "misaki" },
  { t: "美香", r: "mika" }, { t: "美沙", r: "misa" }, { t: "光雄", r: "mitsuo" }, { t: "満男", r: "mitsuo2" },
  { t: "明美", r: "akemi" }, { t: "恵子", r: "keiko" }, { t: "康夫", r: "yasuo" }, { t: "靖幸", r: "yasuyuki" },
  { t: "裕子", r: "yuko" }, { t: "優介", r: "yusuke" }, { t: "優太", r: "yuta2" }, { t: "優里", r: "yuri" },
  { t: "勇太", r: "yuta3" }, { t: "友美", r: "tomomi" }, { t: "由香", r: "yuka" }, { t: "由紀", r: "yuki" },
  { t: "由美", r: "yumi" }, { t: "洋介", r: "yosuke" }, { t: "洋平", r: "yohei" }, { t: "陽子", r: "yoko" },
  { t: "陽介", r: "yosuke2" }, { t: "義雄", r: "yoshio" }, { t: "良太", r: "ryota" }, { t: "亮介", r: "ryosuke" },
  { t: "亮太", r: "ryota2" }, { t: "遼平", r: "ryohei" }, { t: "玲奈", r: "reina" }, { t: "和夫", r: "kazuo" },
  { t: "和樹", r: "kazuki2" }, { t: "和正", r: "kazumasa" }, { t: "和彦", r: "kazuhiko2" }, { t: "和也", r: "kazuya" },
  { t: "亘輝", r: "koki" }, { t: "柊太", r: "shuta" }, { t: "颯太", r: "sota" }, { t: "蒼大", r: "sota2" },
  { t: "悠斗", r: "yuto" }, { t: "悠真", r: "yuma" }, { t: "湊太", r: "sota3" }, { t: "葵衣", r: "aoi" },
  { t: "凛香", r: "rinka" }, { t: "栞里", r: "shiori" }, { t: "紬希", r: "tsumugi" }, { t: "芽依", r: "mei" },
  { t: "結衣", r: "yui" }, { t: "莉央", r: "rio" }, { t: "愛莉", r: "airi" }, { t: "奈央", r: "nao" },
  { t: "咲良", r: "sakura" }, { t: "琴音", r: "kotone" }, { t: "朱里", r: "akari" }, { t: "美羽", r: "miu" },
  { t: "日向", r: "hinata" }, { t: "陽向", r: "hinata2" }, { t: "瑛太", r: "eita" }, { t: "奏太", r: "kanata" },
  { t: "律輝", r: "ritsuki" }, { t: "朔也", r: "sakuya" }, { t: "昴流", r: "subaru" }, { t: "龍之介", r: "ryunosuke" },
  { t: "謙太郎", r: "kentaro" }, { t: "新太郎", r: "shintaro" }, { t: "雄太郎", r: "yutaro" }, { t: "敬太郎", r: "keitaro" },
  { t: "昇平", r: "shohei2" }, { t: "隆史", r: "takashi2" }, { t: "隆之", r: "takayuki2" }, { t: "弘明", r: "hiroaki2" },
  { t: "孝明", r: "takaaki" }, { t: "孝之", r: "takayuki3" }, { t: "信義", r: "nobuyoshi" }, { t: "義明", r: "yoshiaki" },
  { t: "敏明", r: "toshiaki" }, { t: "敏彦", r: "toshihiko" }, { t: "幸夫", r: "yukio" }, { t: "幸治", r: "koji3" },
  { t: "幸恵", r: "sachie" }, { t: "雅子", r: "masako" }, { t: "節子", r: "setsuko" }, { t: "邦彦", r: "kunihiko" },
  { t: "邦男", r: "kunio" }, { t: "昌宏", r: "masahiro" }, { t: "昌平", r: "shohei3" }, { t: "喜一", r: "kiichi" },
  { t: "栄治", r: "eiji" }, { t: "栄作", r: "eisaku" }, { t: "圭輔", r: "keisuke2" }, { t: "泰明", r: "yasuaki" },
  { t: "泰宏", r: "yasuhiro" }, { t: "泰司", r: "yasushi" }, { t: "恒夫", r: "tsuneo" }, { t: "征一", r: "seiichi2" }
];

const JA_COMPANY_ROOTS = [
  ["暁星", "Gyosei", "gyosei"], ["朝霧", "Asagiri", "asagiri"], ["葦原", "Ashihara", "ashihara"], ["天城", "Amagi", "amagi"],
  ["有明", "Ariake", "ariake"], ["淡路", "Awaji", "awaji"], ["伊吹", "Ibuki", "ibuki"], ["岩波", "Iwanami", "iwanami"],
  ["梅園", "Umezono", "umezono"], ["浦和", "Urawa", "urawa"], ["英知", "Eichi", "eichi"], ["遠州", "Enshu", "enshu"],
  ["大淀", "Oyodo", "oyodo"], ["尾張", "Owari", "owari"], ["春日", "Kasuga", "kasuga"], ["霞ヶ浦", "Kasumi", "kasumi"],
  ["葛城", "Katsuragi", "katsuragi"], ["鎌倉", "Kamakura", "kamakura"], ["神楽", "Kagura", "kagura"], ["加茂", "Kamo", "kamo"],
  ["唐津", "Karatsu", "karatsu"], ["川越", "Kawagoe", "kawagoe"], ["菊水", "Kikusui", "kikusui"], ["如月", "Kisaragi", "kisaragi"],
  ["木曽", "Kiso", "kiso"], ["北星", "Hokusei", "hokusei"], ["京橋", "Kyobashi", "kyobashi"], ["桐生", "Kiryu", "kiryu"],
  ["九十九", "Tsukumo", "tsukumo"], ["楠木", "Kusunoki", "kusunoki"], ["熊野", "Kumano", "kumano"], ["鞍馬", "Kurama", "kurama"],
  ["黒潮", "Kuroshio", "kuroshio"], ["桑名", "Kuwana", "kuwana"], ["桂川", "Katsuragawa", "katsuragawa"], ["玄海", "Genkai", "genkai"],
  ["甲斐", "Kai", "kai"], ["光風", "Kofu", "kofu"], ["国分", "Kokubu", "kokubu"], ["湖東", "Koto", "koto"],
  ["五島", "Goto", "goto"], ["金剛", "Kongo", "kongo"], ["西海", "Saikai", "saikai"], ["相模", "Sagami", "sagami"],
  ["桜木", "Sakuragi", "sakuragi"], ["薩摩", "Satsuma", "satsuma"], ["讃岐", "Sanuki", "sanuki"], ["佐渡", "Sado", "sado"],
  ["山陰", "Sanin", "sanin"], ["志賀", "Shiga", "shiga"], ["信濃", "Shinano", "shinano"], ["忍野", "Oshino", "oshino"],
  ["清水", "Shimizu", "shimizu"], ["常磐", "Tokiwa", "tokiwa"], ["白樺", "Shirakaba", "shirakaba"], ["白鳥", "Shiratori", "shiratori"],
  ["新緑", "Shinryoku", "shinryoku"], ["瑞穂", "Mizuho", "mizuho"], ["翠明", "Suimei", "suimei"], ["須磨", "Suma", "suma"],
  ["諏訪", "Suwa", "suwa"], ["青雲", "Seiun", "seiun"], ["清流", "Seiryu", "seiryu"], ["瀬戸内", "Setouchi", "setouchi"],
  ["仙石", "Sengoku", "sengoku"], ["千里", "Senri", "senri"], ["双葉", "Futaba", "futaba"], ["高千穂", "Takachiho", "takachiho"],
  ["高野", "Koya", "koya"], ["多摩", "Tama", "tama"], ["丹波", "Tamba", "tamba"], ["筑波", "Tsukuba", "tsukuba"],
  ["津島", "Tsushima", "tsushima"], ["鶴見", "Tsurumi", "tsurumi"], ["天竜", "Tenryu", "tenryu"], ["東海", "Tokai", "tokai"],
  ["十勝", "Tokachi", "tokachi"], ["常滑", "Tokoname", "tokoname"], ["利根", "Tone", "tone"], ["鳥羽", "Toba", "toba"],
  ["長良", "Nagara", "nagara"], ["那須", "Nasu", "nasu"], ["浪速", "Naniwa", "naniwa"], ["奈良", "Nara", "nara"],
  ["鳴門", "Naruto", "naruto"], ["南風", "Nanpu", "nanpu"], ["新島", "Niijima", "niijima"], ["日南", "Nichinan", "nichinan"],
  ["能登", "Noto", "noto"], ["野辺山", "Nobeyama", "nobeyama"], ["白馬", "Hakuba", "hakuba"], ["箱根", "Hakone", "hakone"],
  ["羽衣", "Hagoromo", "hagoromo"], ["八丈", "Hachijo", "hachijo"], ["浜名", "Hamana", "hamana"], ["播磨", "Harima", "harima"],
  ["春風", "Harukaze", "harukaze"], ["日向", "Hyuga", "hyuga"], ["氷見", "Himi", "himi"], ["比叡", "Hiei", "hiei"],
  ["肥後", "Higo", "higo"], ["備前", "Bizen", "bizen"], ["平戸", "Hirado", "hirado"], ["広尾", "Hiroo", "hiroo"],
  ["深川", "Fukagawa", "fukagawa"], ["富士見", "Fujimi", "fujimi"], ["双見", "Futami", "futami"], ["豊後", "Bungo", "bungo"],
  ["平安", "Heian", "heian"], ["碧南", "Hekinan", "hekinan"], ["星野", "Hoshino", "hoshino"], ["穂高", "Hotaka", "hotaka"],
  ["松島", "Matsushima", "matsushima"], ["真鶴", "Manazuru", "manazuru"], ["三河", "Mikawa", "mikawa"], ["三崎", "Misaki", "misaki"],
  ["三島", "Mishima", "mishima"], ["御岳", "Mitake", "mitake"], ["水戸", "Mito", "mito"], ["美濃", "Mino", "mino"],
  ["美保", "Miho", "miho"], ["宮島", "Miyajima", "miyajima"], ["武蔵", "Musashi", "musashi"], ["室蘭", "Muroran", "muroran"],
  ["明石", "Akashi", "akashi"], ["最上", "Mogami", "mogami"], ["盛岡", "Morioka", "morioka"], ["八ヶ岳", "Yatsugatake", "yatsugatake"],
  ["柳川", "Yanagawa", "yanagawa"], ["矢作", "Yahagi", "yahagi"], ["大和", "Yamato", "yamato"], ["由布", "Yufu", "yufu"],
  ["吉野", "Yoshino", "yoshino"], ["米沢", "Yonezawa", "yonezawa"], ["六甲", "Rokko", "rokko"], ["若狭", "Wakasa", "wakasa"],
  ["和歌", "Waka", "waka"], ["渡良瀬", "Watarase", "watarase"], ["阿蘇", "Aso", "aso"], ["出雲", "Izumo", "izumo"]
];

const JA_COMPANY_INDUSTRIES = [
  ["精密", "Precision", "prec"], ["電装", "Electronics", "elec"], ["工業", "Industries", "ind"],
  ["建機", "Machinery", "mach"], ["商事", "Trading", "trade"], ["物産", "Products", "prod"],
  ["化学", "Chemicals", "chem"], ["技研", "Engineering", "eng"], ["物流", "Logistics", "logi"],
  ["光学", "Optics", "opt"]
];

const JA_COMPANIES = JA_COMPANY_ROOTS.map(([jp, en, slug], i) => {
  const [indJp, indEn, indSlug] = JA_COMPANY_INDUSTRIES[i % JA_COMPANY_INDUSTRIES.length];
  const suffixes = ["株式会社", "有限会社", "合同会社"];
  const suffix = suffixes[i % suffixes.length];
  const prefixSuffix = i % 2 === 0;
  return {
    base: `${jp}${indJp}`,
    suffix,
    prefixSuffix,
    en: `${en} ${indEn} Co., Ltd.`,
    domain: `${slug}-${indSlug}-jp.example.jp`
  };
});

const JA_DEPT_MODIFIERS = [
  "先端材料", "都市環境", "精密加工", "次世代エネルギー", "基盤技術", "地域共創",
  "知能計測", "産業機器", "社会インフラ", "海洋開発", "航空宇宙", "医用機器",
  "光学デバイス", "制御システム", "流体機械", "電子部品", "化学プロセス", "環境分析",
  "品質検査", "設備保全", "生産技術", "資材調達", "物流管理", "顧客支援",
  "製品保証", "安全衛生", "施設管理", "知財法務", "財務経理", "経営企画",
  "人材育成", "広報宣伝", "海外営業", "国内販売", "法人開拓", "特販",
  "広域営業", "西日本", "東日本", "首都圏", "中部圏", "九州圏",
  "情報基盤", "情報セキュリティ", "数理解析", "音響設計", "熱流体", "構造解析",
  "表面処理", "複合材料", "再生資源", "防災技術", "交通システム", "建築設備",
  "農業機械", "食品加工", "包装技術", "繊維開発", "医療情報", "検査機器",
  "電池開発", "半導体実装", "信頼性評価", "事業推進", "業務改革"
];

const JA_DEPT_HEADS = [
  "事業部", "推進室", "開発部", "研究センター", "統括部", "技術部", "企画室", "営業部",
  "管理部", "支援室", "設計部", "製造部", "調査室", "本部", "研究所", "センター",
  "グループ", "ユニット", "セクション", "チーム", "オフィス", "分室", "事業所", "工場",
  "支店", "支社", "営業所", "出張所", "ラボ", "局", "課", "係",
  "室", "部", "部門", "戦略室", "推進部", "運営部", "統括室", "開発室"
];

const JA_TITLE_MODIFIERS = [
  "シニア", "チーフ", "エグゼクティブ", "リード", "プリンシパル", "上級", "統括", "専任",
  "主席", "主任", "特任", "上席", "総括", "筆頭", "第一", "第二",
  "第三", "特別", "常任", "専務", "常務", "代表", "副", "補佐",
  "准", "客員", "嘱託", "専門", "技能", "技術", "業務", "営業",
  "企画", "開発", "研究", "管理", "推進", "監査", "法務", "財務",
  "広報", "品質", "安全", "教育", "海外"
];

const JA_TITLE_HEADS = [
  "ディレクター", "マネージャー", "リーダー", "アーキテクト", "エンジニア", "アナリスト",
  "コンサルタント", "スペシャリスト", "コーディネーター", "プランナー", "デザイナー", "プロデューサー",
  "アドバイザー", "フェロー", "マイスター", "エキスパート", "パートナー", "オフィサー",
  "スーパーバイザー", "インストラクター", "ストラテジスト", "コントローラー", "オーディター", "リサーチャー",
  "部長", "次長", "課長", "係長", "室長", "所長",
  "工場長", "支店長", "支社長", "本部長", "局長", "館長",
  "センター長", "チーム長", "グループ長", "主査", "主幹", "主事",
  "技師", "研究員", "調査役", "相談役", "監査役", "執行役員",
  "参事", "副参事"
];

const JA_BILINGUAL_TITLES = [
  "Senior Technical Advisor", "Principal Systems Specialist", "Lead Product Planner", "Chief Quality Inspector",
  "Executive Research Fellow", "Associate Operations Coordinator", "Senior Plant Supervisor", "Lead Field Technician",
  "Principal Materials Researcher", "Senior Facility Engineer", "Regional Sales Representative", "Corporate Audit Specialist",
  "Senior Safety Officer", "Lead Logistics Planner", "Principal Mechanical Designer", "Executive Project Coordinator",
  "Chief Process Analyst", "Senior Procurement Specialist", "Lead Automation Engineer", "Principal Acoustic Researcher",
  "Associate Finance Controller", "Senior Compliance Advisor", "Lead Packaging Designer", "Principal Thermal Engineer",
  "Chief Maintenance Supervisor", "Senior Training Instructor", "Lead Structural Analyst", "Principal Optics Specialist",
  "Executive Client Liaison", "Senior Manufacturing Planner", "Lead Inventory Coordinator", "Principal Reliability Engineer",
  "Chief Calibration Technician", "Senior Environmental Auditor", "Lead Assembly Supervisor", "Principal Chemical Researcher",
  "Associate Legal Counsel", "Senior Vendor Negotiator", "Lead Testing Specialist", "Principal Network Architect",
  "Chief Security Inspector", "Senior Ergonomics Advisor", "Lead Robotics Engineer", "Principal Sensor Designer",
  "Executive Export Coordinator", "Senior Customs Specialist", "Lead Warehouse Supervisor", "Principal Tooling Engineer",
  "Chief Energy Analyst", "Senior Facility Planner", "Lead CAD Drafter", "Principal Simulation Engineer",
  "Associate Brand Strategist", "Senior Media Publicist", "Lead Documentation Editor"
];

const JA_SLOGANS = [
  "確かな技術で、暮らしの明日を支える", "精密さと誠実さで未来を拓く", "地域の産業とともに歩むものづくり",
  "現場の声から生まれる新しい価値", "安全と品質を第一に、社会へ貢献", "次世代へつなぐ持続可能な工業技術",
  "信頼の設計と妥協なき品質基準", "人と環境が調和する産業基盤を築く", "創造力と実行力で課題を解決する",
  "日本のモノづくりを世界基準へ", "一歩先の技術で産業の安全を守る", "精緻な解析が導く確信のソリューション",
  "お客様との対話から始める製品開発", "変化を恐れず革新を続ける技術集団", "百年先も選ばれる堅実なパートナー",
  "環境負荷を抑えた循環型生産を実現", "細部へのこだわりが信頼の証", "迅速な対応と丁寧な保守サポート",
  "多様な知見を結集し新たな可能性へ", "安心できる社会インフラの創造", "技術と人の調和で豊かな未来へ",
  "高品質な製品を安定してお届け", "挑戦する心と地道な検証の積み重ね", "産業の根幹を支える精密エンジニアリング",
  "豊かな地域社会のための技術革新", "誠実な仕事で長く愛される企業へ", "計測と制御の力で効率を高める",
  "未来の標準をつくる研究開発力", "確かな実績と柔軟な発想の融合", "現場の安全と生産性を両立する",
  "信頼される技術力を次の世代へ", "社会課題に正面から向き合う技術", "誇りを持てる品質をすべての工程で",
  "世界に通用する精密加工の追求", "持続可能な社会を技術で支える"
];

const JA_PREF_CITIES = [
  ["東京都千代田区神田小川町", "1-14-3", "03-"], ["東京都中央区日本橋富沢町", "8-12", "03-"],
  ["東京都港区浜松町", "2-11-6", "03-"], ["東京都新宿区西早稲田", "3-19-8", "03-"],
  ["東京都文京区本郷", "4-22-5", "03-"], ["東京都台東区浅草橋", "5-7-11", "03-"],
  ["東京都墨田区錦糸", "3-16-4", "03-"], ["東京都江東区豊洲", "4-9-18", "03-"],
  ["東京都品川区大崎", "2-15-9", "03-"], ["東京都目黒区青葉台", "3-8-21", "03-"],
  ["東京都大田区蒲田", "5-24-7", "03-"], ["東京都世田谷区三軒茶屋", "1-31-4", "03-"],
  ["東京都渋谷区桜丘町", "18-9", "03-"], ["東京都中野区本町", "2-41-10", "03-"],
  ["東京都杉並区阿佐谷南", "3-12-6", "03-"], ["東京都豊島区南池袋", "2-27-8", "03-"],
  ["東京都北区王子", "1-15-12", "03-"], ["東京都荒川区西日暮里", "4-6-15", "03-"],
  ["大阪府大阪市北区堂島", "2-14-7", "06-"], ["大阪府大阪市中央区瓦町", "3-9-14", "06-"],
  ["大阪府大阪市西区靭本町", "1-17-6", "06-"], ["大阪府大阪市天王寺区上本町", "6-5-13", "06-"],
  ["大阪府大阪市浪速区難波中", "2-8-19", "06-"], ["大阪府大阪市淀川区十三東", "1-21-5", "06-"],
  ["大阪府堺市堺区一条通", "14-8", "06-"], ["大阪府吹田市江坂町", "1-19-11", "06-"],
  ["愛知県名古屋市中区栄", "4-13-7", "052-"], ["愛知県名古屋市中村区名駅南", "2-18-4", "052-"],
  ["愛知県名古屋市東区葵", "3-11-9", "052-"], ["愛知県名古屋市千種区今池", "5-4-16", "052-"],
  ["愛知県名古屋市熱田区金山町", "1-12-8", "052-"], ["愛知県名古屋市昭和区御器所通", "3-7-14", "052-"],
  ["福岡県福岡市博多区博多駅南", "2-10-15", "092-"], ["福岡県福岡市中央区舞鶴", "1-14-9", "092-"],
  ["福岡県福岡市早良区西新", "4-8-12", "092-"], ["福岡県福岡市東区香椎駅前", "2-16-6", "092-"],
  ["神奈川県横浜市西区北幸", "2-13-11", "045-"], ["神奈川県横浜市中区山下町", "74-3", "045-"],
  ["神奈川県横浜市港北区新横浜", "3-18-5", "045-"], ["神奈川県横浜市青葉区美しが丘", "1-9-14", "045-"],
  ["北海道札幌市中央区北三条西", "7-2-8", "011-"], ["北海道札幌市北区北七条西", "4-11-3", "011-"],
  ["北海道札幌市東区北八条東", "3-15-7", "011-"], ["北海道札幌市白石区東札幌", "2-6-19", "011-"],
  ["京都府京都市下京区烏丸通", "612-4", "06-"], ["京都府京都市中京区御池通", "418-2", "06-"],
  ["兵庫県神戸市中央区磯上通", "7-1-18", "06-"], ["兵庫県神戸市兵庫区駅南通", "5-4-9", "06-"],
  ["宮城県仙台市青葉区一番町", "3-10-22", "+81 "], ["宮城県仙台市宮城野区榴岡", "4-5-14", "+81 "],
  ["広島県広島市中区基町", "11-16", "+81 "], ["広島県広島市南区松原町", "9-8", "+81 "],
  ["静岡県静岡市葵区御幸町", "8-14", "+81 "], ["静岡県浜松市中央区板屋町", "104-6", "+81 "],
  ["新潟県新潟市中央区万代", "2-7-19", "+81 "], ["石川県金沢市広岡", "1-12-10", "+81 "],
  ["岡山県岡山市北区幸町", "7-23", "+81 "], ["熊本県熊本市中央区辛島町", "5-18", "+81 "]
];

const JA_BLDG_NAMES = [
  "小川町第一ビル", "富沢スクエア", "浜松町ウエスト", "早稲田テック館", "本郷アカデミア", "浅草橋テラス",
  "錦糸町センター", "豊洲ベイフロント", "大崎ゲートビル", "青葉台パーク", "蒲田サウス館", "三茶プラザ",
  "桜丘レジデンス", "中野ヒルズ", "阿佐谷スクエア", "南池袋タワー", "王子リバー館", "日暮里プレイス",
  "堂島アベニュー", "瓦町パークビル", "靭公園テラス", "上本町セントラル", "難波サウス館", "十三ビジネス棟",
  "一条通スクエア", "江坂フロント", "栄中央プレイス", "名駅南ゲート", "葵ガーデンビル", "今池パーク",
  "金山ウエスト", "御器所プラザ", "博多駅南ビル", "舞鶴アネックス", "西新テラス", "香椎センター",
  "北幸フロント", "山下町スクエア", "新横浜テック館", "美しが丘ビル", "大通ウエスト", "札幌駅北館",
  "東区ビジネス棟", "白石プラザ", "烏丸スクエア", "御池フロント", "磯上テラス", "兵庫セントラル",
  "一番町プレイス", "榴岡センター", "基町パークビル", "松原ゲート", "御幸町スクエア", "板屋町ビル",
  "万代シティ館", "広岡フロント", "幸町テラス", "辛島スクエア"
];

const JA_MOB_PRES = ["090-", "080-", "070-"];

const JA_ADDRESSES = JA_PREF_CITIES.map(([city, num, telPre], i) => {
  const zip = `${100 + ((i * 7 + 13) % 899)}-${String(1000 + ((i * 137 + 41) % 8999))}`;
  const floor = `${2 + (i % 14)}F`;
  return {
    line1: `〒${zip} ${city}${num}`,
    line2: `${JA_BLDG_NAMES[i]} ${floor}`,
    telPre,
    mobPre: JA_MOB_PRES[i % JA_MOB_PRES.length]
  };
});

// ======================== EN ========================

const EN_LAST_NAMES = [
  "Aldridge", "Bannister", "Caldwell", "Davenport", "Ellsworth", "Fairchild", "Gallagher", "Halstead",
  "Ingersoll", "Jermaine", "Kensington", "Lancaster", "MacAllister", "Needham", "Oakhurst", "Pendleton",
  "Quimby", "Radcliffe", "Sanderson", "Tattersall", "Underwood", "Vance", "Wainwright", "Yarborough",
  "Zimmerman", "Ainsworth", "Beaumont", "Carmichael", "Delaney", "Eastwood", "Fitzgerald", "Gainsborough",
  "Harrington", "Ironside", "Jessup", "Kingsley", "Langford", "Marlowe", "Northcott", "Overton",
  "Prescott", "Quigley", "Redmond", "Stafford", "Thackeray", "Upton", "Vernon", "Whitaker",
  "Yardley", "Zeller", "Ashford", "Blackburn", "Carrington", "Drummond", "Emerson", "Fletcher",
  "Garrison", "Hathaway", "Iverson", "Jarvis", "Kendrick", "Livingston", "Meredith", "Norwood",
  "Osgood", "Pemberton", "Quentin", "Remington", "Somerville", "Thornton", "Urquhart", "Vaughn",
  "Westbrook", "Yeager", "Ziegler", "Atkinson", "Bradshaw", "Chamberlain", "Donovan", "Everett",
  "Fullerton", "Goldsmith", "Hawthorne", "Ishmael", "Jennings", "Kilpatrick", "Llewellyn", "Middleton",
  "Newcombe", "Oldham", "Pickering", "Rawlings", "Sinclair", "Treadwell", "Usher", "Valentine",
  "Wetherby", "Yorke", "Zane", "Abbott", "Beckett", "Chalmers", "Devereux", "Eaton",
  "Farnsworth", "Gladstone", "Holbrook", "Inman", "Jacobs", "Keating", "Latham", "Maitland",
  "Neville", "Orchard", "Parrish", "Quince", "Rutherford", "Shepherd", "Templeton", "Ulrich",
  "Vickers", "Wakefield", "Yates", "Zook", "Alcott", "Bramwell", "Clifford", "Dixon",
  "Eldridge", "Farraday", "Granger", "Hollis", "Irwin", "Judd", "Kerrigan", "Linden",
  "Manning", "Nolan", "Osborne", "Paxton", "Quade", "Roscoe", "Shelton", "Talbot",
  "Unwin", "Verner", "Walton", "Yoder", "Zorn", "Archer", "Barton", "Cunningham",
  "Dalton", "Eckert", "Finley", "Gifford", "Hendricks", "Ives", "Jordan", "Keene",
  "Lowell", "Mercer", "Nixon", "Odell", "Pierson", "Quinn", "Ramsey", "Sutton",
  "Tanner", "Ulman", "Vogel", "Winters", "Younger", "Zander", "Bates", "Cromwell",
  "Denham", "Erskine", "Fowler", "Guthrie", "Harlan", "Innes", "Joyce", "Kelsey",
  "Lockwood", "McAllister", "Norton", "Oakes", "Pratt", "Ralston", "Strickland", "Travers",
  "Ullman", "Venable", "Wharton", "Yarbrough", "Albright", "Benson", "Conway", "Dudley"
];

const EN_FIRST_NAMES = [
  "Alistair", "Beatrice", "Cedric", "Daphne", "Edmund", "Felicity", "Gideon", "Helena",
  "Ignatius", "Josephine", "Kenneth", "Lavinia", "Malcolm", "Nadia", "Orson", "Penelope",
  "Quinton", "Rosalind", "Sebastian", "Tabitha", "Ulysses", "Veronica", "Winston", "Xenia",
  "Yolanda", "Zachary", "Adrian", "Bridget", "Clarence", "Delilah", "Elias", "Fiona",
  "Graham", "Harriet", "Ivan", "Jocelyn", "Kieran", "Lillian", "Marcus", "Naomi",
  "Oswald", "Phoebe", "Reginald", "Sylvia", "Theodore", "Ursula", "Victor", "Wendy",
  "Xavier", "Yvonne", "Zeke", "Arthur", "Belinda", "Caleb", "Dorothea", "Ezekiel",
  "Frances", "Garrett", "Hannah", "Isaac", "Juliet", "Keith", "Loretta", "Mitchell",
  "Nora", "Owen", "Priscilla", "Raymond", "Sabrina", "Timothy", "Una", "Vincent",
  "Winifred", "Yusuf", "Zora", "Ambrose", "Brenda", "Conrad", "Denise", "Ernest",
  "Flora", "Gilbert", "Heather", "Irving", "Janice", "Kurt", "Lydia", "Martin",
  "Natalie", "Oliver", "Patricia", "Roland", "Simone", "Trevor", "Valerie", "Walter",
  "Yvette", "Zanele", "Albert", "bonnie", "Clifford", "Diane", "Eugene", "Gail",
  "Howard", "Irene", "Jerome", "Karla", "Leonard", "Miriam", "Nelson", "Opal",
  "Philip", "Rhonda", "Stanley", "Teresa", "Vernon", "Wanda", "Zelda", "Allan",
  "Betsy", "Curtis", "Doris", "Edwin", "Georgia", "Harvey", "Imogen", "Joel",
  "Kristen", "Lloyd", "Madeline", "Norman", "Olive", "Preston", "Rebecca", "Stuart",
  "Thelma", "Vance", "Wilma", "Ansel", "Camille", "Desmond", "Estelle", "Fabian",
  "Gwendolyn", "Hector", "Iris", "Jasper", "Katrina", "Lucian", "Margot", "Nigel",
  "Octavia", "Percy", "Rowena", "Simon", "Tessa", "Wallace", "Astrid", "Barnaby",
  "Celeste", "Dorian", "Evangeline", "foster", "Genevieve", "Hugo", "Ingrid", "Julian",
  "Kendra", "Leander", "Miranda", "Nikolai", "Ophelia", "Phineas", "Ramona", "Sterling",
  "Tatiana", "Wilfred", "Alaric", "Bernice", "Corinne", "Declan", "Eleanor", "Fergus",
  "Gretchen", "Hamish", "Isolde", "Jonah", "Linnea", "Magnus", "Noelle", "Orion",
  "Paloma", "Quentin", "Rhea", "Soren", "Thalia", "Vesper", "Wren", "Zavier"
].map(s => s.charAt(0).toUpperCase() + s.slice(1));

const EN_MIDDLE_INITIALS = [
  "A.B.", "A.K.", "B.C.", "B.L.", "C.D.", "C.M.", "D.E.", "D.N.", "E.F.", "E.P.",
  "F.G.", "F.R.", "G.H.", "G.S.", "H.J.", "H.T.", "J.K.", "J.W.", "K.L.", "K.M.",
  "L.M.", "L.P.", "M.N.", "M.R.", "N.P.", "N.S.", "P.Q.", "P.T.", "R.S.", "R.V.",
  "S.T.", "S.W.", "T.V.", "T.B.", "V.W.", "V.C.", "W.B.", "W.D.", "A.D.", "B.E.",
  "C.F.", "D.G.", "E.H.", "F.J.", "G.K.", "H.L.", "J.M.", "K.N.", "L.R.", "M.S.",
  "N.T.", "P.V.", "R.W.", "S.B.", "T.C.", "V.D.", "W.E.", "A.F.", "B.G.", "C.H.",
  "D.J.", "E.K.", "F.L.", "G.M.", "H.N.", "J.P.", "K.R.", "L.S.", "M.T.", "N.V."
];

const EN_CO_ADJ = [
  "Alder", "Birchwood", "Cedarcrest", "Dunmore", "Elmdale", "Fernbrook", "Glenwood", "Hawthorn",
  "Ironbark", "Juniper", "Kestrel", "Larkspur", "Mapleleaf", "Northfield", "Oakridge", "Pinehurst",
  "Quarry", "Redstone", "Silverwood", "Thornhill", "Upland", "Valeview", "Westmoor", "Yarrow",
  "Amberhill", "Briarwood", "Clearwater", "Deepwater", "Edgewater", "Foxglove", "Goldfinch", "Highland",
  "Ivybridge", "Kingfisher", "Lakeview", "Meadowlark", "Newhaven", "Oakhaven", "Parkside", "Riverbend",
  "Sandstone", "Timberline", "Valleyview", "Windmill", "Ashford", "Brookside", "Coldspring", "Deerfield",
  "Eastbrook", "Fairfield", "Greenfield", "Hillcrest", "Kestrelbay", "Longmeadow", "Millbrook", "Northgate",
  "Oakcrest", "Pleasanton", "Quietwater", "Ridgeway", "Springbrook", "Stonebridge", "Sunridge", "Twinbrook",
  "Waterford", "Whitehall", "Willowcreek", "Woodbridge", "Applegate", "Bayshore"
];

const EN_CO_NOUN = [
  "Instruments", "Manufacturing", "Precision", "Engineering", "Materials", "Logistics", "Packaging",
  "Textiles", "Ceramics", "Metallurgy", "Photonics", "Robotics", "Hydraulics", "Acoustics",
  "Polymers", "Composites", "Fasteners", "Bearings", "Controls", "Turbines"
];

const EN_CO_SUFFIXES = ["Inc.", "LLC", "Corp.", "Ltd.", "LP", "PLC", "Co."];

const EN_COMPANIES = [];
for (let i = 0; i < 140; i++) {
  const adj = EN_CO_ADJ[i % EN_CO_ADJ.length];
  const noun = EN_CO_NOUN[(i + Math.floor(i / EN_CO_ADJ.length) * 3) % EN_CO_NOUN.length];
  const base = `${adj} ${noun}`;
  const suffix = EN_CO_SUFFIXES[i % EN_CO_SUFFIXES.length];
  const domain = `${adj.toLowerCase()}-${noun.toLowerCase()}.example.com`;
  EN_COMPANIES.push({ base, suffix, domain });
}

// 必须不含 func 候选词
const EN_DEPT_MODIFIERS = [
  "Acoustics", "Aerospace", "Agronomy", "Alloys", "Automation", "Avionics",
  "Battery", "Biometrics", "Biotech", "Ceramics", "Chemistry", "Cleanroom",
  "Cloud", "Coatings", "Combustion", "Composites", "Cryogenics", "Cybernetics",
  "Diagnostics", "Drivetrain", "Electrics", "Embedded", "Emission", "Ergonomics",
  "Fabrication", "Fiberoptics", "Fluidics", "Foundry", "Fuelcell", "Genomics",
  "Geomatics", "Hydraulics", "Imaging", "Industrial", "Kinematics", "Laser",
  "Lithography", "Lubrication", "Machining", "Magnetics", "Marine", "Materials",
  "Mechatronics", "Metallurgy", "Metrology", "Microgrid", "Microscopy", "Minerals",
  "Optics", "Packaging", "Photonics", "Pneumatics", "Polymers", "Propulsion",
  "Radiation", "Railways", "Refining", "Refrigeration", "Robotics", "Semiconductor",
  "Sensors", "Solar", "Thermal", "Tribology", "Turbine"
];

const EN_DEPT_HEADS = [
  "Department", "Division", "Unit", "Group", "Branch", "Bureau", "Section",
  "Office", "Center", "Institute", "Team", "Wing", "Sector", "Practice",
  "Studio", "Lab", "Workshop", "Facility", "Station", "Hub",
  "Desk", "Board", "Council", "Guild", "Alliance", "Network", "Platform",
  "Suite", "Cell", "Pod", "Core", "Stream", "Force", "Crew",
  "Band", "Ring", "Zone", "Track", "Line", "Bay"
];

// 290+ 个 lone 前导词：常见英语单词（纯字母，首字母大写，4-10字母，非部门/职能/职级/级别词，非公司法人后缀词，不与 headsAll/dict/func/level 重合）
const EN_LONE_LEADS = [
  "Acorn", "Agate", "Alder", "Almond", "Amber", "Anchor", "Anvil", "Apple", "Apricot", "Arbor",
  "Arrow", "Aspen", "Aster", "Atlas", "Autumn", "Azalea", "Badger", "Bamboo", "Banyan", "Barley",
  "Barrel", "Basalt", "Basket", "Beacon", "Beaver", "Beech", "Beetle", "Beryl", "Birch", "Bison",
  "Blossom", "Bluebell", "Bobcat", "Bonsai", "Boulder", "Bramble", "Breeze", "Briar", "Bridge", "Brook",
  "Buckle", "Buffalo", "Button", "Cactus", "Cairn", "Camellia", "Candle", "Canopy", "Canyon", "Caramel",
  "Caribou", "Carpet", "Carrot", "Carving", "Cascade", "Cashew", "Castle", "Cedar", "Celery", "Chalk",
  "Chalice", "Chariot", "Cherry", "Chestnut", "Chisel", "Cicada", "Cinder", "Cinnamon", "Citron", "Clover",
  "Cobble", "Coconut", "Comet", "Compass", "Condor", "Conifer", "Copper", "Coral", "Cornel", "Cotton",
  "Cougar", "Cove", "Coyote", "Crater", "Creek", "Cricket", "Crocus", "Crystal", "Cuckoo", "Cupboard",
  "Currant", "Curtain", "Cypress", "Daffodil", "Dahlia", "Daisy", "Damson", "Dandelion", "Dawn", "Daybreak",
  "Desert", "Dewdrop", "Diamond", "Dolphin", "Dove", "Dragon", "Drift", "Drizzle", "Dune", "Dusk",
  "Eagle", "Earwig", "Ebony", "Echo", "Eclipse", "Eider", "Elder", "Emerald", "Ermine", "Estuary",
  "Evergreen", "Falcon", "Feather", "Fennel", "Fern", "Ferret", "Fiddle", "Figtree", "Finch", "Firefly",
  "Fjord", "Flame", "Flannel", "Flax", "Flint", "Flower", "Flute", "Foliage", "Forest", "Fossil",
  "Fountain", "Foxglove", "Freesia", "Frost", "Fuchsia", "Gale", "Garden", "Garnet", "Gazelle", "Geyser",
  "Ginger", "Ginkgo", "Glacier", "Glade", "Glimmer", "Globe", "Gopher", "Gorge", "Granite", "Grape",
  "Gravel", "Grove", "Gull", "Harbor", "Hare", "Harp", "Harvest", "Hawk", "Hazel", "Heather",
  "Hedge", "Hemlock", "Heron", "Hibiscus", "Hickory", "Hilltop", "Hollow", "Holly", "Honey", "Horizon",
  "Hornet", "Hound", "Saffron", "Sapphire", "Hyacinth", "Ibex", "Icicle", "Iguana", "Indigo", "Inlet",
  "Iris", "Ironwood", "Island", "Ivory", "Jackal", "Jade", "Jaguar", "Jasmine", "Jaybird", "Juniper",
  "Kestrel", "Kettle", "Kinglet", "Kite", "Kiwi", "Knoll", "Koala", "Lagoon", "Larch", "Lark",
  "Lantern", "Laurel", "Lava", "Lavender", "Leaf", "Lemon", "Leopard", "Lichen", "Lilac", "Lily",
  "Linden", "Linnet", "Lizard", "Lobster", "Locust", "Loom", "Lotus", "Lupine", "Lynx", "Lyre",
  "Mackerel", "Magpie", "Mahogany", "Mallard", "Mango", "Manor", "Maple", "Marble", "Marigold", "Marlin",
  "Marmot", "Marsh", "Marten", "Meadow", "Melon", "Mesa", "Meteor", "Mica", "Millet", "Mimosa",
  "Minnow", "Mirror", "Sparrow", "Monarch", "Moonbeam", "Moor", "Moose", "Walnut", "Moss", "Moth",
  "Mountain", "Mulberry", "Mushroom", "Mustard", "Myrtle", "Narwhal", "Nectar", "Needle", "Nettle", "Newt",
  "Nightjar", "Nutmeg", "Oatmeal", "Obelisk", "Ocelot", "Ochre", "Octopus", "Olive", "Onyx", "Opal",
  "Orchard", "Orchid", "Oriole", "Osprey", "Otter", "Willow", "Oyster", "Paddle", "Pagoda", "Palm",
  "Panther", "Papaya", "Paper", "Parrot", "Parsley", "Pasture", "Pebble", "Pelican", "Penguin", "Peony",
  "Pepper", "Perch", "Petrel", "Pewter", "Pheasant", "Pigeon", "Pillow", "Pinecone", "Pintail", "Pistachio"
];

const EN_DICT_LEADS = ["Centre", "Laboratory", "R&D", "HR", "IT", "Administration"];

// >= 100 通用职能词（单词、不含中心词、不与 lone/dict/level/deptModifiers 重合）
const EN_FUNC_LEADS = [
  "Accounting", "Acquisition", "Actuarial", "Advertising", "Advisory", "Allocation",
  "Analytics", "Appraisal", "Archiving", "Assurance", "Auditing", "Banking",
  "Billing", "Branding", "Brokerage", "Budgeting", "Calibration", "Cataloging",
  "Claims", "Clearing", "Coaching", "Collections", "Commerce", "Communications",
  "Compliance", "Consulting", "Content", "Contracting", "Controlling", "Copywriting",
  "Corporate", "Counseling", "Credit", "Curating", "Custody", "Customer",
  "Customs", "Delivery", "Design", "Dispatch", "Distribution", "Documentation",
  "Drafting", "Economics", "Editing", "Education", "Enablement", "Engagement",
  "Enrichment", "Enterprise", "Estimating", "Ethics", "Evaluation", "Events",
  "Export", "Facilities", "Finance", "Forecasting", "Fulfillment", "Fundraising",
  "Governance", "Grants", "Hospitality", "Import", "Inspection", "Insurance",
  "Integration", "Intelligence", "Inventory", "Investigation", "Investment", "Invoicing",
  "Journalism", "Leasing", "Legal", "Lending", "Licensing", "Litigation",
  "Logistics", "Maintenance", "Manufacturing", "Marketing", "Mediation", "Merchandising",
  "Messaging", "Moderation", "Negotiation", "Onboarding", "Operations", "Optimization",
  "Outreach", "Payroll", "Performance", "Planning", "Procurement", "Production",
  "Programming", "Promotion", "Publishing", "Purchasing", "Quality", "Recruiting",
  "Regulatory", "Reliability", "Reporting", "Research", "Retail", "Retention",
  "Revenue", "Risk", "Safety", "Sales", "Scheduling", "Security"
];

// >= 80 级别/资历/范围修饰词（可含两词组合，不含任何中心词，不含 func 候选里的词）
const EN_LEVEL_LEADS = [
  "Acting", "Adjunct", "Advanced", "Allied", "Alternate", "Apprentice",
  "Area", "Entry Level", "Mid Tier", "Auxiliary", "Cadet", "Central",
  "Certified", "Chartered", "Chief", "City", "Clinical", "Continental",
  "Coordinating", "Core", "County", "Crown", "Dedicated", "Deputy",
  "Designated", "Direct", "Distinguished", "District", "Domestic", "Dual",
  "Emeritus", "Upper Tier", "External", "Federal", "Fellow", "Field",
  "First", "Floor", "Foremost", "Founding", "Frontline", "General",
  "Global", "Graduate", "Grand", "Head", "Honorary", "Incoming",
  "Independent", "Interim", "Internal", "International", "Junior", "Key",
  "Leading", "Licensed", "Local", "Master", "Metropolitan", "Midlevel",
  "Municipal", "National", "Northern", "Official", "Onboard", "Primary",
  "Prime", "Flagship", "Provisional", "Public", "Regional", "Registered",
  "Resident", "Rotating", "Second", "Sectional", "Select", "Senior",
  "Shift", "Special", "Staff", "State", "Subregional", "Supervisory",
  "Supreme", "Technical", "Temporary", "Territorial", "Tier One", "Tier Two",
  "Top", "Unit", "Visiting", "Zonal"
];

// 107 个固定中心词（顺序严格不变）
const EN_HEADS_ALL = [
  "Officer", "Director", "Manager", "Engineer", "Architect", "President", "Consultant", "Analyst", "Specialist", "Counsel",
  "Lead", "Advisor", "Partner", "Associate", "Executive", "Coordinator", "Supervisor", "Representative", "Developer", "Designer",
  "Scientist", "Researcher", "Accountant", "Administrator", "Controller", "Strategist", "Planner", "Producer", "Editor", "Attorney",
  "Auditor", "Recruiter", "Technician", "Programmer", "Secretary", "Assistant", "Chairman", "Chairwoman", "Chairperson", "Principal",
  "Owner", "Founder", "Co-Founder", "Instructor", "Professor", "Lecturer", "Physician", "Treasurer", "Superintendent", "Liaison",
  "Practitioner", "Facilitator", "Estimator", "Inspector", "Investigator", "Curator", "Mediator", "Moderator", "Translator", "Evaluator",
  "Examiner", "Educator", "Negotiator", "Mentor", "Registrar", "Archivist", "Economist", "Therapist", "Pharmacist", "Psychologist",
  "Receptionist", "Journalist", "Technologist", "Publicist", "Chemist", "Biologist", "Geologist", "Trainer", "Buyer", "Dispatcher",
  "Reporter", "Writer", "Organizer", "Scheduler", "Surveyor", "Appraiser", "Underwriter", "Adjuster", "Photographer", "Teacher",
  "Lawyer", "Merchandiser", "Copywriter", "Statistician", "Clinician", "Librarian", "Electrician", "Attendant", "Agent", "Intern",
  "Clerk", "Trainee", "Notary", "Actuary", "Detective", "Nurse", "Foreman"
];

const EN_SLOGANS = [
  "Engineering clarity for complex industries", "Precision crafted for lasting performance",
  "Building resilient supply chains worldwide", "Trusted metallurgy and smart manufacturing",
  "Delivering measurable quality every shift", "Advancing cleaner industrial production",
  "Reliable instrumentation from lab to field", "Practical science for modern infrastructure",
  "Built to spec, tested without compromise", "Connecting regional makers to global trade",
  "Steady craftsmanship in every component", "Solving tough thermal and fluid challenges",
  "Responsible sourcing and durable design", "Turning raw data into safer plants",
  "Precision optics for demanding environments", "Supporting critical facilities around the clock",
  "Materials built for extreme conditions", "Where careful design meets rugged utility",
  "Helping factories run quieter and cleaner", "Dependable hardware for growing networks",
  "Designed for longevity and easy service", "Empowering engineers with sharper tools",
  "Integrity in testing, certainty in delivery", "Modern logistics rooted in local care",
  "Smarter controls for efficient operations", "Crafted with discipline, backed by proof",
  "Bridging research labs and factory floors", "Consistent tolerances across every batch",
  "Cleaner power systems for tomorrow", "Safer workplaces through better sensors",
  "Grounded expertise for industrial growth", "Fast turnaround with strict quality gates",
  "Built by specialists who know the line", "Protecting uptime with predictive diagnostics",
  "Sustainable packaging for global freight"
];

const EN_STREETS = [
  ["412 Market St", "San Francisco, CA 94105", "+1 415-555-", "+1 415-890-"],
  ["880 Congress Ave", "Austin, TX 78701", "+1 512-555-", "+1 512-740-"],
  ["215 Peachtree St NE", "Atlanta, GA 30303", "+1 404-555-", "+1 404-630-"],
  ["340 Madison Ave", "New York, NY 10173", "+1 212-555-", "+1 917-420-"],
  ["150 N Riverside Plaza", "Chicago, IL 60606", "+1 312-555-", "+1 312-810-"],
  ["601 Union St", "Seattle, WA 98101", "+1 206-555-", "+1 206-740-"],
  ["75 State St", "Boston, MA 02109", "+1 617-555-", "+1 617-830-"],
  ["1801 California St", "Denver, CO 80202", "+1 303-555-", "+1 303-690-"],
  ["920 SW Sixth Ave", "Portland, OR 97204", "+1 503-555-", "+1 503-720-"],
  ["250 S 5th St", "Minneapolis, MN 55402", "+1 612-555-", "+1 612-480-"],
  ["14 Bishopsgate", "London EC2N 4BQ, UK", "+44 20 7946 ", "+44 7700 900"],
  ["42 King St West", "Manchester M2 6AZ, UK", "+44 161 496 ", "+44 7700 901"],
  ["91 George St", "Edinburgh EH2 3ES, UK", "+44 131 496 ", "+44 7700 902"],
  ["18 Robinson Rd", "Singapore 048547", "+65 6221 ", "+65 9123 "],
  ["68 Circular Rd", "Singapore 049422", "+65 6334 ", "+65 9234 "],
  ["105 Cecil St", "Singapore 069534", "+65 6445 ", "+65 9345 "],
  ["520 Brickell Key Dr", "Miami, FL 33131", "+1 305-555-", "+1 305-710-"],
  ["400 S Hope St", "Los Angeles, CA 90071", "+1 213-555-", "+1 213-840-"],
  ["1201 Walnut St", "Kansas City, MO 64106", "+1 816-555-", "+1 816-620-"],
  ["301 Grant St", "Pittsburgh, PA 15219", "+1 412-555-", "+1 412-730-"],
  ["1000 Main St", "Houston, TX 77002", "+1 713-555-", "+1 713-860-"],
  ["201 E Washington St", "Phoenix, AZ 85004", "+1 602-555-", "+1 602-750-"],
  ["550 S Tryon St", "Charlotte, NC 28202", "+1 704-555-", "+1 704-680-"],
  ["1700 Farnam St", "Omaha, NE 68102", "+1 402-555-", "+1 402-590-"],
  ["225 W Wacker Dr", "Chicago, IL 60606", "+1 312-660-", "+1 312-910-"],
  ["101 Arch St", "Boston, MA 02110", "+1 617-440-", "+1 617-920-"],
  ["33 Whitehall St", "New York, NY 10004", "+1 212-660-", "+1 646-310-"],
  ["505 Montgomery St", "San Francisco, CA 94111", "+1 415-660-", "+1 415-940-"],
  ["1301 McKinney St", "Houston, TX 77010", "+1 713-440-", "+1 713-950-"],
  ["700 13th St NW", "Washington, DC 20005", "+1 202-555-", "+1 202-640-"]
];

const EN_ADDRESSES = [];
for (let i = 0; i < 60; i++) {
  const [st, cityZip, telPre, mobPre] = EN_STREETS[i % EN_STREETS.length];
  const suite = 200 + i * 17;
  const numShift = i >= EN_STREETS.length ? `${i + 10} ` : "";
  EN_ADDRESSES.push({
    line1: `${numShift}${st}, Suite ${suite}`,
    line2: cityZip,
    telPre,
    mobPre
  });
}

// ======================== ZH-CN ========================

const ZHCN_LAST_NAMES = [
  { t: "安", r: "an" }, { t: "白", r: "bai" }, { t: "班", r: "ban" }, { t: "包", r: "bao" },
  { t: "鲍", r: "bao2" }, { t: "毕", r: "bi" }, { t: "边", r: "bian" }, { t: "卞", r: "bian2" },
  { t: "蔡", r: "cai" }, { t: "曹", r: "cao" }, { t: "岑", r: "cen" }, { t: "常", r: "chang" },
  { t: "车", r: "che" }, { t: "成", r: "cheng" }, { t: "程", r: "cheng2" }, { t: "池", r: "chi" },
  { t: "褚", r: "chu" }, { t: "崔", r: "cui" }, { t: "戴", r: "dai" }, { t: "邓", r: "deng" },
  { t: "丁", r: "ding" }, { t: "董", r: "dong" }, { t: "窦", r: "dou" }, { t: "杜", r: "du" },
  { t: "段", r: "duan" }, { t: "樊", r: "fan" }, { t: "范", r: "fan2" }, { t: "方", r: "fang" },
  { t: "房", r: "fang2" }, { t: "费", r: "fei" }, { t: "冯", r: "feng" }, { t: "符", r: "fu" },
  { t: "傅", r: "fu2" }, { t: "甘", r: "gan" }, { t: "高", r: "gao" }, { t: "葛", r: "ge" },
  { t: "耿", r: "geng" }, { t: "龚", r: "gong" }, { t: "古", r: "gu" }, { t: "顾", r: "gu2" },
  { t: "关", r: "guan" }, { t: "管", r: "guan2" }, { t: "郭", r: "guo" }, { t: "韩", r: "han" },
  { t: "郝", r: "hao" }, { t: "何", r: "he" }, { t: "贺", r: "he2" }, { t: "洪", r: "hong" },
  { t: "侯", r: "hou" }, { t: "胡", r: "hu" }, { t: "华", r: "hua" }, { t: "黄", r: "huang" },
  { t: "霍", r: "huo" }, { t: "姬", r: "ji" }, { t: "纪", r: "ji2" }, { t: "季", r: "ji3" },
  { t: "贾", r: "jia" }, { t: "江", r: "jiang" }, { t: "姜", r: "jiang2" }, { t: "蒋", r: "jiang3" },
  { t: "焦", r: "jiao" }, { t: "金", r: "jin" }, { t: "靳", r: "jin2" }, { t: "景", r: "jing" },
  { t: "康", r: "kang" }, { t: "柯", r: "ke" }, { t: "孔", r: "kong" }, { t: "寇", r: "kou" },
  { t: "赖", r: "lai" }, { t: "蓝", r: "lan" }, { t: "郎", r: "lang" }, { t: "雷", r: "lei" },
  { t: "黎", r: "li" }, { t: "李", r: "li2" }, { t: "连", r: "lian" }, { t: "廉", r: "lian2" },
  { t: "梁", r: "liang" }, { t: "廖", r: "liao" }, { t: "林", r: "lin" }, { t: "凌", r: "ling" },
  { t: "刘", r: "liu" }, { t: "柳", r: "liu2" }, { t: "龙", r: "long" }, { t: "卢", r: "lu" },
  { t: "鲁", r: "lu2" }, { t: "陆", r: "lu3" }, { t: "路", r: "lu4" }, { t: "吕", r: "lv" },
  { t: "罗", r: "luo" }, { t: "骆", r: "luo2" }, { t: "马", r: "ma" }, { t: "毛", r: "mao" },
  { t: "梅", r: "mei" }, { t: "孟", r: "meng" }, { t: "米", r: "mi" }, { t: "苗", r: "miao" },
  { t: "莫", r: "mo" }, { t: "牟", r: "mu" }, { t: "穆", r: "mu2" }, { t: "倪", r: "ni" },
  { t: "聂", r: "nie" }, { t: "宁", r: "ning" }, { t: "牛", r: "niu" }, { t: "欧", r: "ou" },
  { t: "潘", r: "pan" }, { t: "庞", r: "pang" }, { t: "裴", r: "pei" }, { t: "彭", r: "peng" },
  { t: "皮", r: "pi" }, { t: "戚", r: "qi" }, { t: "齐", r: "qi2" }, { t: "钱", r: "qian" },
  { t: "乔", r: "qiao" }, { t: "秦", r: "qin" }, { t: "丘", r: "qiu" }, { t: "邱", r: "qiu2" },
  { t: "曲", r: "qu" }, { t: "屈", r: "qu2" }, { t: "任", r: "ren" }, { t: "容", r: "rong" },
  { t: "阮", r: "ruan" }, { t: "桑", r: "sang" }, { t: "沙", r: "sha" }, { t: "单", r: "shan" },
  { t: "商", r: "shang" }, { t: "邵", r: "shao" }, { t: "申", r: "shen" }, { t: "沈", r: "shen2" },
  { t: "盛", r: "sheng" }, { t: "施", r: "shi" }, { t: "石", r: "shi2" }, { t: "史", r: "shi3" },
  { t: "舒", r: "shu" }, { t: "司", r: "si" }, { t: "宋", r: "song" }, { t: "苏", r: "su" },
  { t: "孙", r: "sun" }, { t: "谭", r: "tan" }, { t: "谈", r: "tan2" }, { t: "汤", r: "tang" },
  { t: "唐", r: "tang2" }, { t: "陶", r: "tao" }, { t: "滕", r: "teng" }, { t: "田", r: "tian" },
  { t: "童", r: "tong" }, { t: "涂", r: "tu" }, { t: "万", r: "wan" }, { t: "汪", r: "wang" },
  { t: "韦", r: "wei" }, { t: "卫", r: "wei2" }, { t: "魏", r: "wei3" }, { t: "温", r: "wen" },
  { t: "文", r: "wen2" }, { t: "翁", r: "weng" }, { t: "吴", r: "wu" }, { t: "武", r: "wu2" },
  { t: "伍", r: "wu3" }, { t: "席", r: "xi" }, { t: "夏", r: "xia" }, { t: "向", r: "xiang" },
  { t: "项", r: "xiang2" }, { t: "萧", r: "xiao" }, { t: "肖", r: "xiao2" }, { t: "谢", r: "xie" },
  { t: "辛", r: "xin" }, { t: "邢", r: "xing" }, { t: "熊", r: "xiong" }, { t: "徐", r: "xu" },
  { t: "许", r: "xu2" }, { t: "薛", r: "xue" }, { t: "严", r: "yan" }, { t: "阎", r: "yan2" },
  { t: "颜", r: "yan3" }, { t: "晏", r: "yan4" }, { t: "杨", r: "yang" }, { t: "姚", r: "yao" },
  { t: "叶", r: "ye" }, { t: "易", r: "yi" }, { t: "殷", r: "yin" }, { t: "尹", r: "yin2" },
  { t: "应", r: "ying" }, { t: "尤", r: "you" }, { t: "于", r: "yu" }, { t: "余", r: "yu2" },
  { t: "俞", r: "yu3" }, { t: "虞", r: "yu4" }, { t: "袁", r: "yuan" }, { t: "岳", r: "yue" },
  { t: "曾", r: "zeng" }, { t: "詹", r: "zhan" }, { t: "张", r: "zhang" }, { t: "章", r: "zhang2" },
  { t: "赵", r: "zhao" }, { t: "郑", r: "zheng" }, { t: "钟", r: "zhong" }, { t: "周", r: "zhou" },
  { t: "朱", r: "zhu" }, { t: "祝", r: "zhu2" }, { t: "庄", r: "zhuang" }, { t: "卓", r: "zhuo" },
  { t: "欧阳", r: "ouyang" }, { t: "诸葛", r: "zhuge" }, { t: "上官", r: "shangguan" }, { t: "司马", r: "sima" },
  { t: "司徒", r: "situ" }, { t: "司空", r: "sikong" }, { t: "司寇", r: "sikou" }, { t: "东方", r: "dongfang" },
  { t: "东郭", r: "dongguo" }, { t: "东门", r: "dongmen" }, { t: "西门", r: "ximen" }, { t: "南宫", r: "nangong" },
  { t: "南门", r: "nanmen" }, { t: "北宫", r: "beigong" }, { t: "夏侯", r: "xiahou" }, { t: "皇甫", r: "huangfu" },
  { t: "尉迟", r: "yuchi" }, { t: "公孙", r: "gongsun" }, { t: "公冶", r: "gongye" }, { t: "公羊", r: "gongyang" },
  { t: "公西", r: "gongxi" }, { t: "公良", r: "gongliang" }, { t: "公祖", r: "gongzu" }, { t: "公仪", r: "gongyi" },
  { t: "长孙", r: "zhangsun" }, { t: "慕容", r: "murong" }, { t: "宇文", r: "yuwen" }, { t: "独孤", r: "dugu" },
  { t: "令狐", r: "linghu" }, { t: "钟离", r: "zhongli" }, { t: "鲜于", r: "xianyu" }, { t: "闾丘", r: "lvqiu" },
  { t: "端木", r: "duanmu" }, { t: "百里", r: "baili" }, { t: "呼延", r: "huyan" }, { t: "申屠", r: "shentu" },
  { t: "闻人", r: "wenren" }, { t: "赫连", r: "helian" }, { t: "澹台", r: "tantai" }, { t: "宗政", r: "zongzheng" },
  { t: "濮阳", r: "puyang" }, { t: "淳于", r: "chunyu" }, { t: "单于", r: "chanyu" }, { t: "太叔", r: "taishu" },
  { t: "仲孙", r: "zhongsun" }, { t: "仲长", r: "zhongchang" }, { t: "叔孙", r: "shusun" }, { t: "季孙", r: "jisun" },
  { t: "孟孙", r: "mengsun" }, { t: "乐正", r: "yuezheng" }, { t: "漆雕", r: "qidiao" }, { t: "谷梁", r: "guliang" },
  { t: "拓跋", r: "tuoba" }, { t: "轩辕", r: "xuanyuan" }, { t: "贺兰", r: "helan" }, { t: "万俟", r: "moqi" },
  { t: "完颜", r: "wanyan" }, { t: "耶律", r: "yelv" }, { t: "纳兰", r: "nalan" }, { t: "夹谷", r: "jiagu" },
  { t: "宰父", r: "zaifu" }, { t: "壤驷", r: "rangsi" }, { t: "羊舌", r: "yangshe" }, { t: "微生", r: "weisheng" },
  { t: "梁丘", r: "liangqiu" }, { t: "左丘", r: "zuoqiu" }, { t: "东野", r: "dongye" }, { t: "段干", r: "duangan" },
  { t: "巫马", r: "wuma" }, { t: "子车", r: "ziche" }, { t: "颛孙", r: "zhuansun" }, { t: "归海", r: "guihai" },
  { t: "亓官", r: "qiguan" }, { t: "第五", r: "diwu" }, { t: "侍其", r: "shiqi" }, { t: "侯史", r: "houshi" },
  { t: "哥舒", r: "geshu" }, { t: "豆卢", r: "doulu" }, { t: "尔朱", r: "erzhu" }, { t: "斛律", r: "hulv" },
  { t: "敖", r: "ao" }, { t: "艾", r: "ai" }, { t: "巴", r: "ba" }, { t: "柏", r: "bai" },
  { t: "贝", r: "bei" }, { t: "贲", r: "ben" }, { t: "暴", r: "bao" }, { t: "卜", r: "bu" },
  { t: "步", r: "bu" }, { t: "别", r: "bie" }, { t: "宾", r: "bin" }, { t: "秉", r: "bing" },
  { t: "伯", r: "bo" }, { t: "帛", r: "bo" }, { t: "褒", r: "bao" }, { t: "拜", r: "bai" },
  { t: "苍", r: "cang" }, { t: "仓", r: "cang" }, { t: "操", r: "cao" }, { t: "查", r: "zha" },
  { t: "柴", r: "chai" }, { t: "昌", r: "chang" }, { t: "畅", r: "chang" }, { t: "晁", r: "chao" },
  { t: "巢", r: "chao" }, { t: "钞", r: "chao" }, { t: "谌", r: "chen" }, { t: "承", r: "cheng" },
  { t: "城", r: "cheng" }, { t: "迟", r: "chi" }, { t: "充", r: "chong" }, { t: "崇", r: "chong" },
  { t: "仇", r: "qiu" }, { t: "储", r: "chu" }, { t: "楚", r: "chu" }, { t: "初", r: "chu" },
  { t: "淳", r: "chun" }, { t: "慈", r: "ci" }, { t: "丛", r: "cong" }, { t: "从", r: "cong" },
  { t: "寸", r: "cun" }, { t: "采", r: "cai" }, { t: "茨", r: "ci" }, { t: "达", r: "da" },
  { t: "笪", r: "da" }, { t: "代", r: "dai" }, { t: "淡", r: "dan" }, { t: "党", r: "dang" },
  { t: "刀", r: "dao" }, { t: "道", r: "dao" }, { t: "德", r: "de" }, { t: "登", r: "deng" },
  { t: "狄", r: "di" }, { t: "邸", r: "di" }, { t: "典", r: "dian" }, { t: "刁", r: "diao" },
  { t: "东", r: "dong" }, { t: "豆", r: "dou" }, { t: "都", r: "du" }, { t: "堵", r: "du" },
  { t: "督", r: "du" }, { t: "端", r: "duan" }, { t: "敦", r: "dun" }, { t: "顿", r: "dun" },
  { t: "多", r: "duo" }, { t: "朵", r: "duo" }, { t: "翟", r: "zhai" }, { t: "鄂", r: "e" },
  { t: "尔", r: "er" }, { t: "佴", r: "er" }, { t: "恩", r: "en" }, { t: "法", r: "fa" },
  { t: "凡", r: "fan" }, { t: "繁", r: "pan" }, { t: "逢", r: "feng" }, { t: "丰", r: "feng" },
  { t: "封", r: "feng" }, { t: "凤", r: "feng" }, { t: "奉", r: "feng" }, { t: "伏", r: "fu" },
  { t: "扶", r: "fu" }, { t: "府", r: "fu" }, { t: "富", r: "fu" }, { t: "付", r: "fu" },
  { t: "甫", r: "fu" }, { t: "复", r: "fu" }, { t: "阜", r: "fu" }, { t: "盖", r: "ge" },
  { t: "干", r: "gan" }, { t: "刚", r: "gang" }, { t: "皋", r: "gao" }, { t: "郜", r: "gao" },
  { t: "戈", r: "ge" }, { t: "革", r: "ge" }, { t: "格", r: "ge" }, { t: "庚", r: "geng" },
  { t: "弓", r: "gong" }, { t: "公", r: "gong" }, { t: "宫", r: "gong" }, { t: "恭", r: "gong" },
  { t: "巩", r: "gong" }, { t: "贡", r: "gong" }, { t: "勾", r: "gou" }, { t: "缑", r: "gou" },
  { t: "苟", r: "gou" }, { t: "辜", r: "gu" }, { t: "谷", r: "gu" }, { t: "官", r: "guan" },
  { t: "灌", r: "guan" }, { t: "广", r: "guang" }, { t: "归", r: "gui" }, { t: "桂", r: "gui" },
  { t: "贵", r: "gui" }, { t: "国", r: "guo" }, { t: "虢", r: "guo" }, { t: "果", r: "guo" },
  { t: "过", r: "guo" }, { t: "哈", r: "ha" }, { t: "海", r: "hai" }, { t: "汉", r: "han" },
  { t: "杭", r: "hang" }, { t: "禾", r: "he" }, { t: "合", r: "he" }, { t: "河", r: "he" },
  { t: "赫", r: "he" }, { t: "鹤", r: "he" }, { t: "黑", r: "hei" }, { t: "恒", r: "heng" },
  { t: "衡", r: "heng" }, { t: "弘", r: "hong" }, { t: "红", r: "hong" }, { t: "宏", r: "hong" },
  { t: "后", r: "hou" }, { t: "厚", r: "hou" }, { t: "呼", r: "hu" }, { t: "虎", r: "hu" },
  { t: "户", r: "hu" }, { t: "扈", r: "hu" }, { t: "花", r: "hua" }, { t: "滑", r: "hua" },
  { t: "怀", r: "huai" }, { t: "淮", r: "huai" }, { t: "桓", r: "huan" }, { t: "宦", r: "huan" },
  { t: "郇", r: "huan" }, { t: "皇", r: "huang" }, { t: "惠", r: "hui" }, { t: "浑", r: "hun" },
  { t: "吉", r: "ji" }, { t: "及", r: "ji" }, { t: "汲", r: "ji" }, { t: "即", r: "ji" },
  { t: "嵇", r: "ji" }, { t: "稽", r: "ji" }, { t: "冀", r: "ji" }, { t: "计", r: "ji" },
  { t: "暨", r: "ji" }, { t: "济", r: "ji" }, { t: "祭", r: "zhai" }, { t: "嘉", r: "jia" },
  { t: "甲", r: "jia" }, { t: "郏", r: "jia" }, { t: "菅", r: "jian" }, { t: "简", r: "jian" },
  { t: "蹇", r: "jian" }, { t: "翦", r: "jian" }, { t: "建", r: "jian" }, { t: "矫", r: "jiao" },
  { t: "揭", r: "jie" }, { t: "解", r: "xie" }, { t: "介", r: "jie" }, { t: "晋", r: "jin" },
  { t: "京", r: "jing" }, { t: "经", r: "jing" }, { t: "荆", r: "jing" }, { t: "井", r: "jing" },
  { t: "靖", r: "jing" }, { t: "敬", r: "jing" }, { t: "居", r: "ju" }, { t: "鞠", r: "ju" },
  { t: "巨", r: "ju" }, { t: "句", r: "gou" }, { t: "隽", r: "juan" }, { t: "君", r: "jun" },
  { t: "钧", r: "jun" }, { t: "开", r: "kai" }, { t: "凯", r: "kai" }, { t: "阚", r: "kan" },
  { t: "亢", r: "kang" }, { t: "科", r: "ke" }, { t: "可", r: "ke" }, { t: "克", r: "ke" },
  { t: "空", r: "kong" }, { t: "库", r: "ku" }, { t: "宽", r: "kuan" }, { t: "匡", r: "kuang" },
  { t: "邝", r: "kuang" }, { t: "旷", r: "kuang" }, { t: "况", r: "kuang" }, { t: "夔", r: "kui" },
  { t: "傀", r: "kui" }, { t: "昆", r: "kun" }, { t: "坤", r: "kun" }, { t: "阔", r: "kuo" },
  { t: "来", r: "lai" }, { t: "莱", r: "lai" }, { t: "兰", r: "lan" }, { t: "劳", r: "lao" },
  { t: "牢", r: "lao" }, { t: "乐", r: "yue" }, { t: "勒", r: "le" }, { t: "冷", r: "leng" },
  { t: "礼", r: "li" }, { t: "厉", r: "li" }, { t: "利", r: "li" }, { t: "栗", r: "li" },
  { t: "郦", r: "li" }, { t: "历", r: "li" }, { t: "练", r: "lian" }, { t: "良", r: "liang" },
  { t: "凉", r: "liang" }, { t: "辽", r: "liao" }, { t: "聊", r: "liao" }, { t: "列", r: "lie" },
  { t: "临", r: "lin" }, { t: "蔺", r: "lin" }, { t: "令", r: "ling" }, { t: "灵", r: "ling" },
  { t: "陵", r: "ling" }, { t: "留", r: "liu" }, { t: "隆", r: "long" }, { t: "娄", r: "lou" },
  { t: "楼", r: "lou" }, { t: "芦", r: "lu" }, { t: "禄", r: "lu" }, { t: "鹿", r: "lu" },
  { t: "逯", r: "lu" }, { t: "栾", r: "luan" }, { t: "伦", r: "lun" }, { t: "洛", r: "luo" },
  { t: "雒", r: "luo" }, { t: "旅", r: "lv" }, { t: "律", r: "lv" }, { t: "麻", r: "ma" },
  { t: "买", r: "mai" }, { t: "麦", r: "mai" }, { t: "满", r: "man" }, { t: "曼", r: "man" },
  { t: "茅", r: "mao" }, { t: "冒", r: "mao" }, { t: "茂", r: "mao" }, { t: "么", r: "yao" },
  { t: "美", r: "mei" }, { t: "门", r: "men" }, { t: "蒙", r: "meng" }, { t: "弥", r: "mi" },
  { t: "糜", r: "mi" }, { t: "秘", r: "bi" }, { t: "密", r: "mi" }, { t: "敏", r: "min" },
  { t: "闵", r: "min" }, { t: "明", r: "ming" }, { t: "铭", r: "ming" }, { t: "墨", r: "mo" },
  { t: "默", r: "mo" }, { t: "母", r: "mu" }, { t: "木", r: "mu" }, { t: "牧", r: "mu" },
  { t: "慕", r: "mu" }, { t: "那", r: "na" }, { t: "纳", r: "na" }, { t: "乃", r: "nai" },
  { t: "南", r: "nan" }, { t: "能", r: "neng" }, { t: "尼", r: "ni" }, { t: "年", r: "nian" },
  { t: "念", r: "nian" }, { t: "钮", r: "niu" }, { t: "农", r: "nong" }, { t: "诺", r: "nuo" },
  { t: "偶", r: "ou" }, { t: "区", r: "ou" }, { t: "盘", r: "pan" }, { t: "培", r: "pei" },
  { t: "佩", r: "pei" }, { t: "朋", r: "peng" }, { t: "蓬", r: "peng" }, { t: "邳", r: "pi" },
  { t: "平", r: "ping" }, { t: "朴", r: "piao" }, { t: "普", r: "pu" }, { t: "浦", r: "pu" },
  { t: "蒲", r: "pu" }, { t: "濮", r: "pu" }, { t: "漆", r: "qi" }, { t: "祁", r: "qi" },
  { t: "岐", r: "qi" }, { t: "旗", r: "qi" }, { t: "杞", r: "qi" }, { t: "启", r: "qi" },
  { t: "千", r: "qian" }, { t: "虔", r: "qian" }, { t: "潜", r: "qian" }, { t: "强", r: "qiang" },
  { t: "桥", r: "qiao" }, { t: "樵", r: "qiao" }, { t: "钦", r: "qin" }, { t: "芹", r: "qin" },
  { t: "勤", r: "qin" }, { t: "青", r: "qing" }, { t: "清", r: "qing" }, { t: "庆", r: "qing" },
  { t: "邛", r: "qiong" }, { t: "裘", r: "qiu" }, { t: "秋", r: "qiu" }, { t: "求", r: "qiu" },
  { t: "蘧", r: "qu" }, { t: "瞿", r: "qu" }, { t: "渠", r: "qu" }, { t: "全", r: "quan" },
  { t: "权", r: "quan" }, { t: "泉", r: "quan" }, { t: "阙", r: "que" }, { t: "群", r: "qun" },
  { t: "冉", r: "ran" }, { t: "饶", r: "rao" }, { t: "仁", r: "ren" }, { t: "荣", r: "rong" },
  { t: "融", r: "rong" }, { t: "戎", r: "rong" }, { t: "柔", r: "rou" }, { t: "如", r: "ru" },
  { t: "茹", r: "ru" }, { t: "儒", r: "ru" }, { t: "汝", r: "ru" }, { t: "瑞", r: "rui" },
  { t: "芮", r: "rui" }, { t: "润", r: "run" }, { t: "若", r: "ruo" }, { t: "萨", r: "sa" },
  { t: "赛", r: "sai" }, { t: "三", r: "san" }, { t: "山", r: "shan" }, { t: "杉", r: "shan" },
  { t: "善", r: "shan" }, { t: "赏", r: "shang" }, { t: "尚", r: "shang" }, { t: "韶", r: "shao" },
  { t: "召", r: "shao" }, { t: "佘", r: "she" }, { t: "折", r: "she" }, { t: "赦", r: "she" },
  { t: "莘", r: "shen" }, { t: "慎", r: "shen" }, { t: "生", r: "sheng" }, { t: "胜", r: "sheng" },
  { t: "圣", r: "sheng" }, { t: "师", r: "shi" }, { t: "时", r: "shi" }, { t: "世", r: "shi" },
  { t: "寿", r: "shou" }, { t: "守", r: "shou" }, { t: "首", r: "shou" }, { t: "书", r: "shu" },
  { t: "疏", r: "shu" }, { t: "叔", r: "shu" }, { t: "束", r: "shu" }, { t: "树", r: "shu" },
  { t: "帅", r: "shuai" }, { t: "双", r: "shuang" }, { t: "霜", r: "shuang" }, { t: "水", r: "shui" },
  { t: "税", r: "shui" }, { t: "顺", r: "shun" }, { t: "舜", r: "shun" }, { t: "硕", r: "shuo" },
  { t: "朔", r: "shuo" }, { t: "斯", r: "si" }, { t: "思", r: "si" }, { t: "驷", r: "si" },
  { t: "佀", r: "si" }, { t: "松", r: "song" }, { t: "宿", r: "su" }, { t: "粟", r: "su" },
  { t: "素", r: "su" }, { t: "随", r: "sui" }, { t: "睢", r: "sui" }, { t: "遂", r: "sui" },
  { t: "索", r: "suo" }, { t: "锁", r: "suo" }, { t: "台", r: "tai" }, { t: "邰", r: "tai" },
  { t: "太", r: "tai" }, { t: "泰", r: "tai" }, { t: "覃", r: "tan" }, { t: "檀", r: "tan" },
  { t: "棠", r: "tang" }, { t: "堂", r: "tang" }, { t: "铁", r: "tie" }, { t: "廷", r: "ting" },
  { t: "庭", r: "ting" }, { t: "亭", r: "ting" }, { t: "通", r: "tong" }, { t: "同", r: "tong" },
  { t: "彤", r: "tong" }, { t: "佟", r: "tong" }, { t: "图", r: "tu" }, { t: "屠", r: "tu" },
  { t: "徒", r: "tu" }, { t: "拓", r: "tuo" }, { t: "庹", r: "tuo" }, { t: "完", r: "wan" },
  { t: "宛", r: "wan" }, { t: "皖", r: "wan" }, { t: "望", r: "wang" }, { t: "危", r: "wei" },
  { t: "威", r: "wei" }, { t: "维", r: "wei" }, { t: "蔚", r: "wei" }, { t: "闻", r: "wen" },
  { t: "汶", r: "wen" }, { t: "瓮", r: "weng" }, { t: "沃", r: "wo" }, { t: "乌", r: "wu" },
  { t: "巫", r: "wu" }, { t: "无", r: "wu" }, { t: "梧", r: "wu" }, { t: "习", r: "xi" },
  { t: "析", r: "xi" }, { t: "希", r: "xi" }, { t: "溪", r: "xi" }, { t: "锡", r: "xi" },
  { t: "熙", r: "xi" }, { t: "袭", r: "xi" }, { t: "喜", r: "xi" }, { t: "冼", r: "xian" },
  { t: "仙", r: "xian" }, { t: "先", r: "xian" }, { t: "鲜", r: "xian" }, { t: "咸", r: "xian" },
  { t: "贤", r: "xian" }, { t: "显", r: "xian" }, { t: "宪", r: "xian" }, { t: "羡", r: "xian" },
  { t: "香", r: "xiang" }, { t: "相", r: "xiang" }, { t: "祥", r: "xiang" }, { t: "翔", r: "xiang" },
  { t: "晓", r: "xiao" }, { t: "孝", r: "xiao" }, { t: "笑", r: "xiao" }, { t: "兴", r: "xing" },
  { t: "星", r: "xing" }, { t: "休", r: "xiu" }, { t: "修", r: "xiu" }, { t: "秀", r: "xiu" },
  { t: "须", r: "xu" }, { t: "绪", r: "xu" }, { t: "宣", r: "xuan" }, { t: "玄", r: "xuan" },
  { t: "轩", r: "xuan" }, { t: "旋", r: "xuan" }, { t: "学", r: "xue" }, { t: "雪", r: "xue" },
  { t: "寻", r: "xun" }, { t: "荀", r: "xun" }, { t: "训", r: "xun" }, { t: "亚", r: "ya" },
  { t: "雅", r: "ya" }, { t: "延", r: "yan" }, { t: "岩", r: "yan" }, { t: "燕", r: "yan" },
  { t: "彦", r: "yan" }, { t: "羊", r: "yang" }, { t: "阳", r: "yang" }, { t: "仰", r: "yang" },
  { t: "尧", r: "yao" }, { t: "耀", r: "yao" }, { t: "耶", r: "ye" }, { t: "冶", r: "ye" },
  { t: "野", r: "ye" }, { t: "仪", r: "yi" }, { t: "宜", r: "yi" }, { t: "义", r: "yi" },
  { t: "艺", r: "yi" }, { t: "屹", r: "yi" }, { t: "益", r: "yi" }, { t: "翼", r: "yi" },
  { t: "毅", r: "yi" }, { t: "阴", r: "yin" }, { t: "音", r: "yin" }, { t: "银", r: "yin" },
  { t: "印", r: "yin" }, { t: "英", r: "ying" }, { t: "盈", r: "ying" }, { t: "营", r: "ying" },
  { t: "永", r: "yong" }, { t: "雍", r: "yong" }, { t: "游", r: "you" }, { t: "鱼", r: "yu" },
  { t: "渔", r: "yu" }, { t: "宇", r: "yu" }, { t: "羽", r: "yu" }, { t: "禹", r: "yu" },
  { t: "玉", r: "yu" }, { t: "郁", r: "yu" }, { t: "喻", r: "yu" }, { t: "御", r: "yu" },
  { t: "豫", r: "yu" }, { t: "元", r: "yuan" }, { t: "原", r: "yuan" }, { t: "源", r: "yuan" },
  { t: "苑", r: "yuan" }, { t: "越", r: "yue" }, { t: "云", r: "yun" }, { t: "芸", r: "yun" },
  { t: "允", r: "yun" }, { t: "郓", r: "yun" }, { t: "宰", r: "zai" }, { t: "赞", r: "zan" },
  { t: "臧", r: "zang" }, { t: "泽", r: "ze" }, { t: "迮", r: "ze" }, { t: "展", r: "zhan" },
  { t: "战", r: "zhan" }, { t: "湛", r: "zhan" }, { t: "彰", r: "zhang" }, { t: "招", r: "zhao" },
  { t: "肇", r: "zhao" }, { t: "哲", r: "zhe" }, { t: "真", r: "zhen" }, { t: "甄", r: "zhen" },
  { t: "振", r: "zhen" }, { t: "镇", r: "zhen" }, { t: "支", r: "zhi" }, { t: "植", r: "zhi" },
  { t: "智", r: "zhi" }, { t: "志", r: "zhi" }, { t: "治", r: "zhi" }, { t: "仲", r: "zhong" },
  { t: "诸", r: "zhu" }, { t: "竺", r: "zhu" }, { t: "紫", r: "zi" }, { t: "訾", r: "zi" },
  { t: "宗", r: "zong" }, { t: "邹", r: "zou" }, { t: "祖", r: "zu" }, { t: "左", r: "zuo" }
];

const ZHCN_FIRST_SYL = [
  ["安", "an"], ["柏", "bai"], ["博", "bo"], ["晨", "chen"], ["成", "cheng"], ["承", "cheng"], ["达", "da"], ["德", "de"],
  ["东", "dong"], ["凡", "fan"], ["芳", "fang"], ["飞", "fei"], ["峰", "feng"], ["海", "hai"], ["涵", "han"], ["浩", "hao"],
  ["恒", "heng"], ["宏", "hong"], ["华", "hua"], ["辉", "hui"], ["嘉", "jia"], ["建", "jian"], ["健", "jian"], ["杰", "jie"],
  ["洁", "jie"], ["锦", "jin"], ["静", "jing"], ["俊", "jun"], ["凯", "kai"], ["康", "kang"], ["坤", "kun"], ["兰", "lan"],
  ["朗", "lang"], ["乐", "le"], ["磊", "lei"], ["立", "li"], ["丽", "li"], ["亮", "liang"], ["林", "lin"], ["敏", "min"],
  ["明", "ming"], ["铭", "ming"], ["宁", "ning"], ["鹏", "peng"], ["平", "ping"], ["琪", "qi"], ["启", "qi"], ["强", "qiang"],
  ["清", "qing"], ["晴", "qing"], ["庆", "qing"], ["然", "ran"], ["荣", "rong"], ["瑞", "rui"], ["森", "sen"], ["山", "shan"],
  ["珊", "shan"], ["胜", "sheng"], ["盛", "sheng"], ["思", "si"], ["松", "song"], ["涛", "tao"], ["天", "tian"], ["婷", "ting"],
  ["彤", "tong"], ["伟", "wei"], ["文", "wen"], ["雯", "wen"], ["曦", "xi"], ["翔", "xiang"], ["晓", "xiao"], ["欣", "xin"],
  ["新", "xin"], ["鑫", "xin"], ["信", "xin"], ["星", "xing"], ["兴", "xing"], ["旭", "xu"], ["轩", "xuan"], ["雪", "xue"],
  ["雅", "ya"], ["亚", "ya"], ["岩", "yan"], ["燕", "yan"], ["扬", "yang"], ["阳", "yang"], ["洋", "yang"], ["耀", "yao"],
  ["一", "yi"], ["依", "yi"], ["怡", "yi"], ["艺", "yi"], ["逸", "yi"], ["英", "ying"], ["盈", "ying"], ["永", "yong"],
  ["勇", "yong"], ["宇", "yu"], ["雨", "yu"], ["玉", "yu"]
];

const ZHCN_FIRST_NAMES = [];
const seenCnFn = new Set();
for (let i = 0; ZHCN_FIRST_NAMES.length < 200 && i < 1000; i++) {
  const a = ZHCN_FIRST_SYL[i % ZHCN_FIRST_SYL.length];
  const b = ZHCN_FIRST_SYL[(i * 11 + 5 + Math.floor(i / ZHCN_FIRST_SYL.length)) % ZHCN_FIRST_SYL.length];
  if (a[0] === b[0]) continue;
  const t = `${a[0]}${b[0]}`;
  if (seenCnFn.has(t)) continue;
  seenCnFn.add(t);
  ZHCN_FIRST_NAMES.push({ t, r: `${a[1]}${b[1]}` });
}

const ZHCN_EN_FIRST_NAMES = [
  "Aaron", "Abigail", "Alan", "Alice", "Amber", "Andrew", "Angela", "Annie", "Arthur", "Austin",
  "Bella", "Benjamin", "Betty", "Brian", "Bruce", "Caleb", "Calvin", "Carol", "Chloe", "Chris",
  "Claire", "Clara", "Colin", "Daisy", "Daniel", "David", "Derek", "Diana", "Doris", "Dylan",
  "Eddie", "Edgar", "Edwin", "Elaine", "Elena", "Eli", "Elisa", "ellen", "Emily", "Emma",
  "Eric", "Ethan", "Eva", "Evan", "Felix", "Fiona", "Frank", "Gavin", "Grace", "Grant",
  "Hannah", "Harry", "Hazel", "Helen", "Henry", "Holly", "Irene", "Iris", "Isaac", "Ivan",
  "Jack", "Jacob", "James", "Jason", "Jenny", "Jerry", "Jesse", "Joanna", "Joyce", "Julia",
  "Justin", "Karen", "Keith", "Kelly", "Kevin"
].map(s => s.charAt(0).toUpperCase() + s.slice(1));

const ZHCN_CO_PREFIX = [
  ["江海", "Jianghai", "jianghai"], ["天衡", "Tianheng", "tianheng"], ["启航", "Qihang", "qihang"], ["远景", "Yuanjing", "yuanjing"],
  ["华辰", "Huachen", "huachen"], ["恒瑞", "Hengrui", "hengrui"], ["联创", "Lianchuang", "lianchuang"], ["新锐", "Xinrui", "xinrui"],
  ["博远", "Boyuan", "boyuan"], ["信达", "Xinda", "xinda"], ["鼎盛", "Dingsheng", "dingsheng"], ["明德", "Mingde", "mingde"],
  ["景泰", "Jingtai", "jingtai"], ["清源", "Qingyuan", "qingyuan"], ["星河", "Xinghe", "xinghe"], ["瑞丰", "Ruifeng", "ruifeng"],
  ["宏达", "Hongda", "hongda"], ["骏捷", "Junjie", "junjie"], ["科迪", "Kedi", "kedi"], ["智汇", "Zhihui", "zhihui"],
  ["诚通", "Chengtong", "chengtong"], ["安邦", "Anbang", "anbang"], ["盛世", "Shengshi", "shengshi"], ["朗润", "Langrun", "langrun"],
  ["中科", "Zhongke", "zhongke"], ["德润", "Derun", "derun"], ["金石", "Jinshi", "jinshi"], ["汇通", "Huitong", "huitong"],
  ["锦绣", "Jinxiu", "jinxiu"], ["泰康", "Taikang", "taikang"], ["正大", "Zhengda", "zhengda"], ["嘉诚", "Jiacheng", "jiacheng"],
  ["亿达", "Yida", "yida"], ["同方", "Tongfang", "tongfang"], ["万象", "Wanxiang", "wanxiang"], ["鸿远", "Hongyuan", "hongyuan"],
  ["光华", "Guanghua", "guanghua"], ["晨光", "Chenguang", "chenguang"], ["云帆", "Yunfan", "yunfan"], ["飞跃", "Feiyue", "feiyue"],
  ["卓越", "Zhuoyue", "zhuoyue"], ["立信", "Lixin", "lixin"], ["恒信", "Hengxin", "hengxin"], ["天宇", "Tianyu", "tianyu"],
  ["海纳", "Haina", "haina"], ["聚力", "Juli", "juli"], ["永安", "Yongan", "yongan"], ["荣盛", "Rongsheng", "rongsheng"],
  ["凯歌", "Kaige", "kaige"], ["铭远", "Mingyuan", "mingyuan"], ["振华", "Zhenhua", "zhenhua"], ["康泰", "Kangtai", "kangtai"],
  ["百川", "Baichuan", "baichuan"], ["千寻", "Qianxun", "qianxun"], ["青松", "Qingsong", "qingsong"], ["翠微", "Cuiwei", "cuiwei"],
  ["兰亭", "Lanting", "lanting"], ["梅溪", "Meixi", "meixi"], ["竹林", "Zhulin", "zhulin"], ["松涛", "Songtao", "songtao"],
  ["鹤鸣", "Heming", "heming"], ["凤栖", "Fengqi", "fengqi"], ["龙腾", "Longteng", "longteng"], ["虎跃", "Huyue", "huyue"],
  ["燕归", "Yangui", "yangui"], ["雁南", "Yannan", "yannan"], ["鹭岛", "Ludao", "ludao"], ["鸥翔", "Ouxiang", "ouxiang"],
  ["春晖", "Chunhui", "chunhui"], ["夏荷", "Xiahe", "xiahe"]
];

const ZHCN_CO_MID = [
  ["精密", "Precision", "prec"], ["工业", "Industrial", "ind"], ["测控", "Instrumentation", "inst"],
  ["光学", "Optics", "opt"], ["新材", "Materials", "mat"], ["物流", "Logistics", "logi"],
  ["机电", "Electromechanical", "em"], ["环保", "Environmental", "env"], ["装备", "Equipment", "eq"],
  ["信息", "Information", "info"]
];

const ZHCN_CO_SUFFIXES = ["有限公司", "股份有限公司", "科技有限公司", "实业有限公司"];

const ZHCN_COMPANIES = [];
for (let i = 0; i < 140; i++) {
  const [pCn, pEn, pSlug] = ZHCN_CO_PREFIX[i % ZHCN_CO_PREFIX.length];
  const [mCn, mEn, mSlug] = ZHCN_CO_MID[(i + Math.floor(i / ZHCN_CO_PREFIX.length) * 3) % ZHCN_CO_MID.length];
  const suffix = ZHCN_CO_SUFFIXES[i % ZHCN_CO_SUFFIXES.length];
  ZHCN_COMPANIES.push({
    base: `${pCn}${mCn}`,
    suffix,
    en: `${pEn} ${mEn} Co., Ltd.`,
    domain: `${pSlug}-${mSlug}-cn.example.cn`
  });
}

const ZHCN_DEPT_MODIFIERS = [
  "华北区域", "华东区域", "华南区域", "西南区域", "精密制造", "智能传感",
  "自动化控制", "材料测试", "光电技术", "热工设备", "流体动力", "能源管理",
  "环保工程", "供应链", "采购物流", "生产运营", "设备维护", "工艺研发",
  "质量保证", "安全监管", "工业设计", "软件平台", "网络运维", "信息安全",
  "数据分析", "企业规划", "战略投资", "法律合规", "财务审计", "预算控制",
  "人力资源", "培训发展", "行政后勤", "公共关系", "市场推广", "品牌建设",
  "渠道拓展", "大客户", "国际贸易", "售后服务", "技术支持", "现场工程",
  "项目管理", "产品规划", "标准制定", "知识产权", "文档管理", "检测认证",
  "实验室", "中试基地", "装配车间", "模具开发", "表面处理", "包装储运",
  "新能源", "半导体", "医疗器械", "轨道交通", "航空部件", "海洋工程",
  "智慧园区", "建筑节能", "仪器仪表", "化学分析", "声学测试"
];

const ZHCN_DEPT_HEADS = [
  "事业部", "业务部", "研发部", "技术部", "工程部", "制造部", "生产部", "品控部",
  "质检部", "采购部", "物流部", "销售部", "市场部", "运营部", "管理部", "行政部",
  "财务部", "审计部", "法务部", "人事部", "企划部", "信息部", "运维部", "客服部",
  "中心", "研发中心", "技术中心", "服务中心", "运营中心", "调度中心", "办公室", "研究室",
  "实验室", "工作室", "项目组", "工作组", "处", "科", "室", "组"
];

const ZHCN_TITLE_MODIFIERS = [
  "高级", "资深", "首席", "主任", "主管", "特聘", "专职", "执行",
  "常务", "联席", "代理", "见习", "助理", "副", "总", "区域",
  "大区", "全国", "海外", "集团", "项目", "业务", "技术", "研发",
  "工程", "制造", "生产", "质量", "安全", "采购", "物流", "销售",
  "市场", "运营", "行政", "财务", "审计", "法务", "人事", "信息",
  "数据", "产品", "设计", "咨询", "培训"
];

const ZHCN_TITLE_HEADS = [
  "总监", "经理", "主管", "主任", "顾问", "专员", "助理", "代表",
  "工程师", "架构师", "分析师", "规划师", "设计师", "研究员", "实验员", "技术员",
  "操作员", "检验员", "审计师", "会计师", "律师", "翻译", "编辑", "记者",
  "讲师", "培训师", "协调员", "调度员", "采购员", "销售员", "客服专员", "行政专员",
  "项目经理", "产品经理", "技术总监", "运营总监", "财务总监", "市场总监", "人事总监", "总工",
  "副总工", "厂长", "副厂长", "站长", "队长", "组长", "班长", "科长",
  "处长", "部长"
];

const ZHCN_BILINGUAL_TITLES = [
  "Senior Project Engineer", "Regional Sales Manager", "Quality Assurance Specialist", "Lead Mechanical Designer",
  "Principal Process Analyst", "Operations Coordinator", "Technical Support Advisor", "Supply Chain Planner",
  "Financial Audit Specialist", "Corporate Legal Counsel", "Manufacturing Supervisor", "Research Lab Technician",
  "Procurement Lead", "Safety Compliance Officer", "Automation Engineer", "Information Security Analyst",
  "Client Service Representative", "Training Program Instructor", "Product Planning Specialist", "Facilities Maintenance Lead",
  "International Trade Coordinator", "Materials Testing Engineer", "Logistics Operations Analyst", "Calibration Specialist",
  "Packaging Design Engineer", "Environmental Health Officer", "Software Systems Developer", "Network Operations Specialist",
  "Brand Communications Planner", "Human Resources Coordinator", "Equipment Reliability Engineer", "Production Scheduling Lead",
  "Vendor Relations Specialist", "Documentation Control Editor", "Industrial Ergonomics Advisor", "Instrumentation Technician",
  "Warehouse Operations Supervisor", "Cost Estimation Analyst", "Customer Success Coordinator", "Acoustic Testing Specialist",
  "Thermal Engineering Lead", "Cleanroom Operations Officer", "Field Service Technician", "Patent Research Analyst",
  "Inventory Control Specialist", "Assembly Line Supervisor", "Optical Systems Engineer", "Standards Compliance Advisor",
  "Commercial Contracts Specialist", "Business Planning Analyst"
];

const ZHCN_SLOGANS = [
  "精益求精的工业制造伙伴", "以可靠技术服务现代产业", "专注精密测控与自动化方案", "严谨测试守护每一道工序",
  "绿色低碳驱动可持续发展", "扎实工艺打造耐用工业装备", "以客户需求为导向的技术创新", "连接实验室与产线的桥梁",
  "稳健运营助力产业链升级", "高标准质检成就长期信赖", "用心做好每一个精密部件", "高效协同创造持久产业价值",
  "持续研发提升设备运行效率", "可靠交付与全周期技术支持", "专业团队护航复杂工程落地", "坚守品质底线服务全球市场",
  "科学管理赋能现代化工厂", "以数据洞察优化生产节拍", "安全环保融入生产每个环节", "专注细节成就卓越工业体验",
  "深耕基础材料与工艺革新", "灵活定制满足多元行业场景", "诚信协作共创产业新生态", "用工程实力解决一线难题",
  "让每台设备发挥稳定效能", "追求零缺陷的制造标准", "立足本土服务广阔工业市场", "技术积累铸就行业口碑",
  "务实创新推动产业高质量发展", "贴心售后保障产线持续运转", "智能监测守护工厂安全运行", "匠心工艺传承工业精神",
  "精准测量助力科研与生产", "全流程追溯确保产品一致性", "开放合作共建可靠供应链"
];

const ZHCN_DISTRICTS = [
  ["北京市朝阳区建国路", "118号", "010-"], ["北京市海淀区中关村南大街", "34号", "010-"],
  ["北京市西城区金融大街", "27号", "010-"], ["北京市东城区王府井大街", "88号", "010-"],
  ["北京市丰台区南四环西路", "188号", "010-"], ["北京市大兴区荣华南路", "15号", "010-"],
  ["上海市浦东新区世纪大道", "1568号", "021-"], ["上海市静安区南京西路", "1266号", "021-"],
  ["上海市徐汇区漕溪北路", "398号", "021-"], ["上海市黄浦区淮海中路", "333号", "021-"],
  ["上海市长宁区虹桥路", "1438号", "021-"], ["上海市闵行区申虹路", "928号", "021-"],
  ["广东省深圳市南山区科苑南路", "3099号", "0755-"], ["广东省深圳市福田区深南大道", "6008号", "0755-"],
  ["广东省深圳市罗湖区人民南路", "2008号", "0755-"], ["广东省深圳市宝安区新安六路", "1002号", "0755-"],
  ["广东省深圳市龙岗区龙翔大道", "8033号", "0755-"], ["广东省深圳市龙华区梅龙大道", "2199号", "0755-"],
  ["浙江省杭州市西湖区文三路", "478号", "0571-"], ["浙江省杭州市滨江区江南大道", "3850号", "0571-"],
  ["浙江省杭州市上城区解放东路", "45号", "0571-"], ["浙江省杭州市余杭区文一西路", "998号", "0571-"],
  ["浙江省杭州市拱墅区湖墅南路", "316号", "0571-"], ["浙江省杭州市萧山区市心北路", "857号", "0571-"],
  ["四川省成都市高新区天府大道北段", "1700号", "028-"], ["四川省成都市锦江区红星路三段", "1号", "028-"],
  ["四川省成都市武侯区人民南路四段", "27号", "028-"], ["四川省成都市青羊区顺城大街", "269号", "028-"],
  ["四川省成都市成华区建设路", "55号", "028-"], ["四川省成都市金牛区沙湾路", "258号", "028-"],
  ["广东省广州市天河区珠江东路", "16号", "020-"], ["广东省广州市越秀区东风中路", "410号", "020-"],
  ["广东省广州市海珠区新港东路", "1068号", "020-"], ["广东省广州市黄埔区科学大道", "182号", "020-"],
  ["广东省广州市荔湾区康王中路", "486号", "020-"], ["广东省广州市番禺区汉溪大道东", "388号", "020-"],
  ["江苏省南京市鼓楼区中山北路", "283号", "025-"], ["江苏省南京市建邺区江东中路", "359号", "025-"],
  ["江苏省南京市玄武区中山路", "18号", "025-"], ["江苏省南京市秦淮区汉中路", "89号", "025-"],
  ["江苏省南京市栖霞区仙林大道", "163号", "025-"], ["江苏省南京市雨花台区软件大道", "109号", "025-"],
  ["湖北省武汉市武昌区中南路", "99号", "+86 "], ["湖北省武汉市江汉区建设大道", "568号", "+86 "],
  ["湖北省武汉市洪山区珞喻路", "766号", "+86 "], ["陕西省西安市雁塔区唐延路", "35号", "+86 "],
  ["陕西省西安市碑林区南大街", "88号", "+86 "], ["重庆市渝中区民权路", "28号", "+86 "],
  ["重庆市渝北区金开大道", "1228号", "+86 "], ["天津市和平区南京路", "189号", "+86 "],
  ["天津市南开区卫津路", "92号", "+86 "], ["江苏省苏州市工业园区苏州大道西", "205号", "+86 "],
  ["江苏省无锡市滨湖区太湖大道", "1688号", "+86 "], ["福建省厦门市思明区鹭江道", "100号", "+86 "],
  ["山东省青岛市市南区香港中路", "61号", "+86 "], ["辽宁省大连市中山区中山路", "136号", "+86 "],
  ["湖南省长沙市岳麓区麓谷大道", "627号", "+86 "], ["安徽省合肥市蜀山区长江西路", "669号", "+86 "]
];

const ZHCN_BUILDINGS = [
  "建国商务大厦", "中关村科技园", "金融中心B座", "东城广场", "丰台科创楼", "亦庄产业园",
  "世纪金融大厦", "静安国际中心", "漕溪商务楼", "淮海商业大厦", "虹桥商务中心", "虹桥汇广场",
  "科苑创新大厦", "深南国际中心", "人民南商务楼", "宝安科创中心", "龙岗信息大厦", "龙华产业广场",
  "文三科技大厦", "滨江创新中心", "解放东商务楼", "未来科技大厦", "湖墅商业中心", "萧山信息港",
  "天府国际广场", "红星商务大厦", "武侯科创楼", "顺城中心", "成华商务园", "沙湾科技楼",
  "珠江国际大厦", "越秀金融中心", "琶洲会展楼", "科学城科创园", "康王商务广场", "汉溪商业中心",
  "鼓楼科技大厦", "河西金融城", "玄武商务中心", "新街口国际楼", "仙林科创园", "软件谷大厦",
  "中南商务楼", "江汉金融中心", "光谷科技大厦", "高新国际广场", "南大街商务楼", "解放碑中心",
  "两江科创大厦", "和平商业广场", "南开科技园", "园区金融中心", "太湖科创大厦", "鹭江国际中心",
  "香港中路大厦", "中山商务中心", "麓谷科技广场", "蜀山科创中心"
];

const ZHCN_MOB_PRES = ["+86 135 ", "+86 136 ", "+86 137 ", "+86 138 ", "+86 139 ", "+86 150 ", "+86 186 "];

const ZHCN_ADDRESSES = ZHCN_DISTRICTS.map(([street, num, telPre], i) => {
  const floor = `${3 + (i % 18)}层${101 + (i % 9)}室`;
  return {
    line1: `${street}${num}`,
    line2: `${ZHCN_BUILDINGS[i]} ${floor}`,
    telPre,
    mobPre: ZHCN_MOB_PRES[i % ZHCN_MOB_PRES.length]
  };
});

// ======================== ZH-TW ========================

const ZHTW_LAST_NAMES = [
  { t: "陳", r: "chen" }, { t: "林", r: "lin" }, { t: "黃", r: "huang" }, { t: "張", r: "chang" },
  { t: "李", r: "li" }, { t: "王", r: "wang" }, { t: "吳", r: "wu" }, { t: "劉", r: "liu" },
  { t: "蔡", r: "tsai" }, { t: "楊", r: "yang" }, { t: "許", r: "hsu" }, { t: "鄭", r: "cheng" },
  { t: "謝", r: "hsieh" }, { t: "洪", r: "hung" }, { t: "郭", r: "kuo" }, { t: "邱", r: "chiu" },
  { t: "曾", r: "tseng" }, { t: "廖", r: "liao" }, { t: "賴", r: "lai" }, { t: "徐", r: "hsu2" },
  { t: "周", r: "chou" }, { t: "葉", r: "yeh" }, { t: "蘇", r: "su" }, { t: "莊", r: "chuang" },
  { t: "呂", r: "lu" }, { t: "江", r: "chiang" }, { t: "何", r: "ho" }, { t: "蕭", r: "hsiao" },
  { t: "羅", r: "lo" }, { t: "高", r: "kao" }, { t: "潘", r: "pan" }, { t: "簡", r: "chien" },
  { t: "朱", r: "chu" }, { t: "鍾", r: "chung" }, { t: "彭", r: "peng" }, { t: "游", r: "yu" },
  { t: "詹", r: "chan" }, { t: "胡", r: "hu" }, { t: "施", r: "shih" }, { t: "沈", r: "shen" },
  { t: "余", r: "yu2" }, { t: "盧", r: "lu2" }, { t: "梁", r: "liang" }, { t: "趙", r: "chao" },
  { t: "顏", r: "yen" }, { t: "柯", r: "ko" }, { t: "翁", r: "weng" }, { t: "魏", r: "wei" },
  { t: "孫", r: "sun" }, { t: "戴", r: "tai" }, { t: "范", r: "fan" }, { t: "方", r: "fang" },
  { t: "宋", r: "sung" }, { t: "鄧", r: "teng" }, { t: "杜", r: "tu" }, { t: "傅", r: "fu" },
  { t: "侯", r: "hou" }, { t: "曹", r: "tsao" }, { t: "溫", r: "wen" }, { t: "薛", r: "hsueh" },
  { t: "丁", r: "ting" }, { t: "馬", r: "ma" }, { t: "蔣", r: "chiang2" }, { t: "唐", r: "tang" },
  { t: "卓", r: "cho" }, { t: "藍", r: "lan" }, { t: "馮", r: "feng" }, { t: "姚", r: "yao" },
  { t: "石", r: "shih2" }, { t: "董", r: "tung" }, { t: "紀", r: "chi" }, { t: "歐", r: "ou" },
  { t: "程", r: "cheng2" }, { t: "連", r: "lien" }, { t: "古", r: "ku" }, { t: "汪", r: "wang2" },
  { t: "湯", r: "tang2" }, { t: "姜", r: "chiang3" }, { t: "田", r: "tien" }, { t: "康", r: "kang" },
  { t: "鄒", r: "tsou" }, { t: "白", r: "pai" }, { t: "涂", r: "tu2" }, { t: "尤", r: "yu3" },
  { t: "巫", r: "wu2" }, { t: "韓", r: "han" }, { t: "龔", r: "kung" }, { t: "嚴", r: "yen2" },
  { t: "袁", r: "yuan" }, { t: "鐘", r: "chung2" }, { t: "黎", r: "li2" }, { t: "金", r: "chin" },
  { t: "阮", r: "juan" }, { t: "陸", r: "lu3" }, { t: "倪", r: "ni" }, { t: "夏", r: "hsia" },
  { t: "童", r: "tung2" }, { t: "邵", r: "shao" }, { t: "柳", r: "liu2" }, { t: "錢", r: "chien2" },
  { t: "譚", r: "tan" }, { t: "陶", r: "tao" }, { t: "韋", r: "wei2" }, { t: "葛", r: "ko2" },
  { t: "官", r: "kuan" }, { t: "甘", r: "kan" }, { t: "辛", r: "hsin" }, { t: "秦", r: "chin2" },
  { t: "武", r: "wu3" }, { t: "萬", r: "wan" }, { t: "段", r: "tuan" }, { t: "雷", r: "lei" },
  { t: "尹", r: "yin" }, { t: "孔", r: "kung2" }, { t: "史", r: "shih3" }, { t: "毛", r: "mao" },
  { t: "章", r: "chang2" }, { t: "賀", r: "ho2" }, { t: "顧", r: "ku2" }, { t: "孟", r: "meng" },
  { t: "龍", r: "lung" }, { t: "熊", r: "hsiung" }, { t: "焦", r: "chiao" }, { t: "崔", r: "tsui" },
  { t: "任", r: "jen" }, { t: "譚", r: "tan2" }, { t: "莫", r: "mo" }, { t: "洪", r: "hung2" },
  { t: "俞", r: "yu4" }, { t: "俞", r: "yu5" }, { t: "包", r: "pao" }, { t: "左", r: "tso" },
  { t: "伍", r: "wu4" }, { t: "凌", r: "ling" }, { t: "霍", r: "huo" }, { t: "常", r: "chang3" },
  { t: "盛", r: "sheng" }, { t: "齊", r: "chi2" }, { t: "易", r: "yi" }, { t: "喬", r: "chiao2" },
  { t: "文", r: "wen2" }, { t: "安", r: "an" }, { t: "屈", r: "chu2" }, { t: "舒", r: "shu" },
  { t: "樊", r: "fan2" }, { t: "祝", r: "chu3" }, { t: "耿", r: "keng" }, { t: "裴", r: "pei" },
  { t: "畢", r: "pi" }, { t: "費", r: "fei" }, { t: "岳", r: "yueh" }, { t: "繆", r: "miao" },
  { t: "邢", r: "hsing" }, { t: "季", r: "chi3" }, { t: "翟", r: "chai" }, { t: "項", r: "hsiang" },
  { t: "房", r: "fang2" }, { t: "成", r: "cheng3" }, { t: "龐", r: "pang" }, { t: "關", r: "kuan2" },
  { t: "牟", r: "mou" }, { t: "穆", r: "mu" }, { t: "祁", r: "chi4" }, { t: "苗", r: "miao2" },
  { t: "向", r: "hsiang2" }, { t: "商", r: "shang" }, { t: "卜", r: "pu" }, { t: "申", r: "shen2" },
  { t: "虞", r: "yu6" }, { t: "殷", r: "yin2" }, { t: "駱", r: "lo2" }, { t: "池", r: "chih" },
  { t: "歐陽", r: "ouyang" }, { t: "司徒", r: "szutu" }, { t: "上官", r: "shangkuan" }, { t: "諸葛", r: "chuko" },
  { t: "皇甫", r: "huangfu" }, { t: "司馬", r: "szuma" }, { t: "夏侯", r: "hsiahou" }, { t: "鍾離", r: "chungli" },
  { t: "長孫", r: "changsun" }, { t: "宇文", r: "yuwen" }, { t: "慕容", r: "muyung" }, { t: "鮮于", r: "hsienyu" },
  { t: "端木", r: "tuanmu" }, { t: "百里", r: "paili" }, { t: "東郭", r: "tungkuo" }, { t: "南宮", r: "nankung" },
  { t: "公孫", r: "kungsun" }, { t: "令狐", r: "linghu" }, { t: "獨孤", r: "tuku" }, { t: "申屠", r: "shentu" },
  { t: "聞人", r: "wenjen" }, { t: "赫連", r: "helien" }, { t: "澹台", r: "tantai" }, { t: "公冶", r: "kungyeh" },
  { t: "宗政", r: "tsungcheng" }, { t: "濮陽", r: "puyang" }, { t: "淳于", r: "chunyu" }, { t: "單于", r: "chanyu" }
].filter((item, idx, arr) => arr.findIndex(x => x.t === item.t) === idx);

// 补足到 200 个（确保去重后仍有 >= 200）
const EXTRA_ZHTW_LAST = [
  { t: "樊城", r: "fancheng" }, { t: "平", r: "ping" }, { t: "谷", r: "ku3" }, { t: "蒲", r: "pu2" },
  { t: "曲", r: "chu4" }, { t: "魯", r: "lu4" }, { t: "韋莊", r: "weichuang" }, { t: "藍田", r: "lantien" },
  { t: "查", r: "cha" }, { t: "岑", r: "tsen" }, { t: "梅", r: "mei" }, { t: "容", r: "jung" },
  { t: "班", r: "pan2" }, { t: "鮑", r: "pao2" }, { t: "邊", r: "pien" }, { t: "卞", r: "pien2" },
  { t: "司空", r: "sikong" }, { t: "司寇", r: "sikou" }, { t: "司城", r: "sicheng" }, { t: "司鴻", r: "sihong" },
  { t: "東方", r: "dongfang" }, { t: "東門", r: "dongmen" }, { t: "西門", r: "ximen" }, { t: "南門", r: "nanmen" },
  { t: "北宮", r: "beigong" }, { t: "東宮", r: "donggong" }, { t: "東野", r: "dongye" }, { t: "東鄉", r: "dongxiang" },
  { t: "東里", r: "dongli" }, { t: "尉遲", r: "yuchi" }, { t: "公羊", r: "gongyang" }, { t: "公西", r: "gongxi" },
  { t: "公良", r: "gongliang" }, { t: "公祖", r: "gongzu" }, { t: "公儀", r: "gongyi" }, { t: "公伯", r: "gongbo" },
  { t: "公乘", r: "gongcheng" }, { t: "公孟", r: "gongmeng" }, { t: "公仲", r: "gongzhong" }, { t: "公叔", r: "gongshu" },
  { t: "太叔", r: "taishu" }, { t: "仲孫", r: "zhongsun" }, { t: "仲長", r: "zhongchang" }, { t: "叔孫", r: "shusun" },
  { t: "季孫", r: "jisun" }, { t: "孟孫", r: "mengsun" }, { t: "樂正", r: "yuezheng" }, { t: "漆雕", r: "qidiao" },
  { t: "穀梁", r: "guliang" }, { t: "拓跋", r: "tuoba" }, { t: "軒轅", r: "xuanyuan" }, { t: "賀蘭", r: "helan" },
  { t: "閭丘", r: "lvqiu" }, { t: "萬俟", r: "moqi" }, { t: "完顏", r: "wanyan" }, { t: "耶律", r: "yelv" },
  { t: "納蘭", r: "nalan" }, { t: "夾谷", r: "jiagu" }, { t: "宰父", r: "zaifu" }, { t: "壤駟", r: "rangsi" },
  { t: "羊舌", r: "yangshe" }, { t: "微生", r: "weisheng" }, { t: "梁丘", r: "liangqiu" }, { t: "左丘", r: "zuoqiu" },
  { t: "段干", r: "duangan" }, { t: "巫馬", r: "wuma" }, { t: "子車", r: "ziche" }, { t: "顓孫", r: "zhuansun" },
  { t: "歸海", r: "guihai" }, { t: "亓官", r: "qiguan" }, { t: "第五", r: "diwu" }, { t: "呼延", r: "huyan" },
  { t: "侍其", r: "shiqi" }, { t: "侯史", r: "houshi" }, { t: "哥舒", r: "geshu" }, { t: "豆盧", r: "doulu" },
  { t: "爾朱", r: "erzhu" }, { t: "斛律", r: "hulv" }, { t: "賀拔", r: "heba" }, { t: "賀若", r: "heruo" },
  { t: "達奚", r: "daxi" }, { t: "僕固", r: "pugu" }, { t: "契苾", r: "qibi" }, { t: "愛新", r: "aixin" },
  { t: "敖", r: "ao" }, { t: "艾", r: "ai" }, { t: "巴", r: "ba" }, { t: "柏", r: "bai" },
  { t: "貝", r: "bei" }, { t: "賁", r: "ben" }, { t: "暴", r: "bao" }, { t: "步", r: "bu" },
  { t: "別", r: "bie" }, { t: "賓", r: "bin" }, { t: "秉", r: "bing" }, { t: "伯", r: "bo" },
  { t: "帛", r: "bo" }, { t: "褒", r: "bao" }, { t: "拜", r: "bai" }, { t: "蒼", r: "cang" },
  { t: "倉", r: "cang" }, { t: "操", r: "cao" }, { t: "柴", r: "chai" }, { t: "昌", r: "chang" },
  { t: "暢", r: "chang" }, { t: "晁", r: "chao" }, { t: "巢", r: "chao" }, { t: "鈔", r: "chao" },
  { t: "諶", r: "chen" }, { t: "承", r: "cheng" }, { t: "城", r: "cheng" }, { t: "遲", r: "chi" },
  { t: "充", r: "chong" }, { t: "崇", r: "chong" }, { t: "仇", r: "qiu" }, { t: "儲", r: "chu" },
  { t: "楚", r: "chu" }, { t: "初", r: "chu" }, { t: "淳", r: "chun" }, { t: "慈", r: "ci" },
  { t: "叢", r: "cong" }, { t: "從", r: "cong" }, { t: "寸", r: "cun" }, { t: "采", r: "cai" },
  { t: "茨", r: "ci" }, { t: "達", r: "da" }, { t: "笪", r: "da" }, { t: "代", r: "dai" },
  { t: "淡", r: "dan" }, { t: "黨", r: "dang" }, { t: "刀", r: "dao" }, { t: "道", r: "dao" },
  { t: "德", r: "de" }, { t: "登", r: "deng" }, { t: "狄", r: "di" }, { t: "邸", r: "di" },
  { t: "典", r: "dian" }, { t: "刁", r: "diao" }, { t: "東", r: "dong" }, { t: "豆", r: "dou" },
  { t: "都", r: "du" }, { t: "堵", r: "du" }, { t: "督", r: "du" }, { t: "端", r: "duan" },
  { t: "敦", r: "dun" }, { t: "頓", r: "dun" }, { t: "多", r: "duo" }, { t: "朵", r: "duo" },
  { t: "鄂", r: "e" }, { t: "爾", r: "er" }, { t: "佴", r: "er" }, { t: "恩", r: "en" },
  { t: "法", r: "fa" }, { t: "凡", r: "fan" }, { t: "繁", r: "pan" }, { t: "逢", r: "feng" },
  { t: "豐", r: "feng" }, { t: "封", r: "feng" }, { t: "鳳", r: "feng" }, { t: "奉", r: "feng" },
  { t: "伏", r: "fu" }, { t: "扶", r: "fu" }, { t: "府", r: "fu" }, { t: "富", r: "fu" },
  { t: "付", r: "fu" }, { t: "甫", r: "fu" }, { t: "復", r: "fu" }, { t: "阜", r: "fu" },
  { t: "蓋", r: "ge" }, { t: "干", r: "gan" }, { t: "剛", r: "gang" }, { t: "皋", r: "gao" },
  { t: "郜", r: "gao" }, { t: "戈", r: "ge" }, { t: "革", r: "ge" }, { t: "格", r: "ge" },
  { t: "庚", r: "geng" }, { t: "弓", r: "gong" }, { t: "公", r: "gong" }, { t: "宮", r: "gong" },
  { t: "恭", r: "gong" }, { t: "鞏", r: "gong" }, { t: "貢", r: "gong" }, { t: "勾", r: "gou" },
  { t: "緱", r: "gou" }, { t: "苟", r: "gou" }, { t: "辜", r: "gu" }, { t: "灌", r: "guan" },
  { t: "廣", r: "guang" }, { t: "歸", r: "gui" }, { t: "桂", r: "gui" }, { t: "貴", r: "gui" },
  { t: "國", r: "guo" }, { t: "虢", r: "guo" }, { t: "果", r: "guo" }, { t: "過", r: "guo" },
  { t: "哈", r: "ha" }, { t: "海", r: "hai" }, { t: "漢", r: "han" }, { t: "杭", r: "hang" },
  { t: "禾", r: "he" }, { t: "合", r: "he" }, { t: "河", r: "he" }, { t: "赫", r: "he" },
  { t: "鶴", r: "he" }, { t: "黑", r: "hei" }, { t: "恆", r: "heng" }, { t: "衡", r: "heng" },
  { t: "弘", r: "hong" }, { t: "紅", r: "hong" }, { t: "宏", r: "hong" }, { t: "后", r: "hou" },
  { t: "厚", r: "hou" }, { t: "呼", r: "hu" }, { t: "虎", r: "hu" }, { t: "戶", r: "hu" },
  { t: "扈", r: "hu" }, { t: "花", r: "hua" }, { t: "滑", r: "hua" }, { t: "懷", r: "huai" },
  { t: "淮", r: "huai" }, { t: "桓", r: "huan" }, { t: "宦", r: "huan" }, { t: "郇", r: "huan" },
  { t: "皇", r: "huang" }, { t: "惠", r: "hui" }, { t: "渾", r: "hun" }, { t: "姬", r: "ji" },
  { t: "吉", r: "ji" }, { t: "及", r: "ji" }, { t: "汲", r: "ji" }, { t: "即", r: "ji" },
  { t: "嵇", r: "ji" }, { t: "稽", r: "ji" }, { t: "冀", r: "ji" }, { t: "計", r: "ji" },
  { t: "暨", r: "ji" }, { t: "濟", r: "ji" }, { t: "祭", r: "zhai" }, { t: "嘉", r: "jia" },
  { t: "賈", r: "jia" }, { t: "甲", r: "jia" }, { t: "郟", r: "jia" }, { t: "菅", r: "jian" },
  { t: "蹇", r: "jian" }, { t: "翦", r: "jian" }, { t: "建", r: "jian" }, { t: "矯", r: "jiao" },
  { t: "揭", r: "jie" }, { t: "解", r: "xie" }, { t: "介", r: "jie" }, { t: "靳", r: "jin" },
  { t: "晉", r: "jin" }, { t: "景", r: "jing" }, { t: "京", r: "jing" }, { t: "經", r: "jing" },
  { t: "荊", r: "jing" }, { t: "井", r: "jing" }, { t: "靖", r: "jing" }, { t: "敬", r: "jing" },
  { t: "居", r: "ju" }, { t: "鞠", r: "ju" }, { t: "巨", r: "ju" }, { t: "句", r: "gou" },
  { t: "雋", r: "juan" }, { t: "君", r: "jun" }, { t: "鈞", r: "jun" }, { t: "開", r: "kai" },
  { t: "凱", r: "kai" }, { t: "闞", r: "kan" }, { t: "亢", r: "kang" }, { t: "科", r: "ke" },
  { t: "可", r: "ke" }, { t: "克", r: "ke" }, { t: "寇", r: "kou" }, { t: "空", r: "kong" },
  { t: "庫", r: "ku" }, { t: "寬", r: "kuan" }, { t: "匡", r: "kuang" }, { t: "鄺", r: "kuang" },
  { t: "曠", r: "kuang" }, { t: "況", r: "kuang" }, { t: "夔", r: "kui" }, { t: "傀", r: "kui" },
  { t: "昆", r: "kun" }, { t: "坤", r: "kun" }, { t: "闊", r: "kuo" }, { t: "來", r: "lai" },
  { t: "萊", r: "lai" }, { t: "蘭", r: "lan" }, { t: "郎", r: "lang" }, { t: "勞", r: "lao" },
  { t: "牢", r: "lao" }, { t: "樂", r: "yue" }, { t: "勒", r: "le" }, { t: "冷", r: "leng" },
  { t: "禮", r: "li" }, { t: "厲", r: "li" }, { t: "利", r: "li" }, { t: "栗", r: "li" },
  { t: "酈", r: "li" }, { t: "歷", r: "li" }, { t: "練", r: "lian" }, { t: "廉", r: "lian" },
  { t: "良", r: "liang" }, { t: "涼", r: "liang" }, { t: "遼", r: "liao" }, { t: "聊", r: "liao" },
  { t: "列", r: "lie" }, { t: "臨", r: "lin" }, { t: "藺", r: "lin" }, { t: "令", r: "ling" },
  { t: "靈", r: "ling" }, { t: "陵", r: "ling" }, { t: "留", r: "liu" }, { t: "隆", r: "long" },
  { t: "婁", r: "lou" }, { t: "樓", r: "lou" }, { t: "蘆", r: "lu" }, { t: "路", r: "lu" },
  { t: "祿", r: "lu" }, { t: "鹿", r: "lu" }, { t: "逯", r: "lu" }, { t: "欒", r: "luan" },
  { t: "倫", r: "lun" }, { t: "洛", r: "luo" }, { t: "雒", r: "luo" }, { t: "旅", r: "lv" },
  { t: "律", r: "lv" }, { t: "麻", r: "ma" }, { t: "買", r: "mai" }, { t: "麥", r: "mai" },
  { t: "滿", r: "man" }, { t: "曼", r: "man" }, { t: "茅", r: "mao" }, { t: "冒", r: "mao" },
  { t: "茂", r: "mao" }, { t: "么", r: "yao" }, { t: "美", r: "mei" }, { t: "門", r: "men" },
  { t: "蒙", r: "meng" }, { t: "米", r: "mi" }, { t: "彌", r: "mi" }, { t: "糜", r: "mi" },
  { t: "秘", r: "bi" }, { t: "密", r: "mi" }, { t: "敏", r: "min" }, { t: "閔", r: "min" },
  { t: "明", r: "ming" }, { t: "銘", r: "ming" }, { t: "墨", r: "mo" }, { t: "默", r: "mo" },
  { t: "母", r: "mu" }, { t: "木", r: "mu" }, { t: "牧", r: "mu" }, { t: "慕", r: "mu" },
  { t: "那", r: "na" }, { t: "納", r: "na" }, { t: "乃", r: "nai" }, { t: "南", r: "nan" },
  { t: "能", r: "neng" }, { t: "尼", r: "ni" }, { t: "聶", r: "nie" }, { t: "年", r: "nian" },
  { t: "念", r: "nian" }, { t: "寧", r: "ning" }, { t: "牛", r: "niu" }, { t: "鈕", r: "niu" },
  { t: "農", r: "nong" }, { t: "諾", r: "nuo" }, { t: "偶", r: "ou" }, { t: "區", r: "ou" },
  { t: "盤", r: "pan" }, { t: "培", r: "pei" }, { t: "佩", r: "pei" }, { t: "朋", r: "peng" },
  { t: "蓬", r: "peng" }, { t: "皮", r: "pi" }, { t: "邳", r: "pi" }, { t: "朴", r: "piao" },
  { t: "普", r: "pu" }, { t: "濮", r: "pu" }, { t: "戚", r: "qi" }, { t: "漆", r: "qi" },
  { t: "岐", r: "qi" }, { t: "旗", r: "qi" }, { t: "杞", r: "qi" }, { t: "啟", r: "qi" },
  { t: "千", r: "qian" }, { t: "虔", r: "qian" }, { t: "潛", r: "qian" }, { t: "強", r: "qiang" },
  { t: "橋", r: "qiao" }, { t: "樵", r: "qiao" }, { t: "欽", r: "qin" }, { t: "芹", r: "qin" },
  { t: "勤", r: "qin" }, { t: "青", r: "qing" }, { t: "清", r: "qing" }, { t: "慶", r: "qing" },
  { t: "邛", r: "qiong" }, { t: "裘", r: "qiu" }, { t: "秋", r: "qiu" }, { t: "求", r: "qiu" },
  { t: "蘧", r: "qu" }, { t: "瞿", r: "qu" }, { t: "渠", r: "qu" }, { t: "全", r: "quan" },
  { t: "權", r: "quan" }, { t: "泉", r: "quan" }, { t: "闕", r: "que" }, { t: "群", r: "qun" },
  { t: "冉", r: "ran" }, { t: "饒", r: "rao" }, { t: "仁", r: "ren" }, { t: "榮", r: "rong" },
  { t: "融", r: "rong" }, { t: "戎", r: "rong" }, { t: "柔", r: "rou" }, { t: "如", r: "ru" },
  { t: "茹", r: "ru" }, { t: "儒", r: "ru" }, { t: "汝", r: "ru" }, { t: "瑞", r: "rui" },
  { t: "芮", r: "rui" }, { t: "潤", r: "run" }, { t: "若", r: "ruo" }, { t: "薩", r: "sa" },
  { t: "賽", r: "sai" }, { t: "桑", r: "sang" }, { t: "沙", r: "sha" }, { t: "單", r: "shan" },
  { t: "莘", r: "shen" }, { t: "慎", r: "shen" }, { t: "師", r: "shi" }, { t: "壽", r: "shou" },
  { t: "司", r: "si" }, { t: "隨", r: "sui" }, { t: "睢", r: "sui" }, { t: "鎖", r: "suo" },
  { t: "談", r: "tan" }, { t: "覃", r: "tan" }, { t: "滕", r: "teng" }, { t: "佟", r: "tong" },
  { t: "屠", r: "tu" }, { t: "席", r: "xi" }, { t: "冼", r: "xian" }, { t: "肖", r: "xiao" },
  { t: "荀", r: "xun" }, { t: "閻", r: "yan" }, { t: "晏", r: "yan" }, { t: "應", r: "ying" },
  { t: "于", r: "yu" }, { t: "臧", r: "zang" }, { t: "甄", r: "zhen" }, { t: "宗", r: "zong" }
];
for (const x of EXTRA_ZHTW_LAST) {
  if (!ZHTW_LAST_NAMES.some(y => y.t === x.t)) ZHTW_LAST_NAMES.push(x);
}

const ZHTW_FIRST_SYL = [
  ["冠", "kuan"], ["志", "chih"], ["建", "chien"], ["家", "chia"], ["宗", "tsung"], ["政", "cheng"], ["明", "ming"], ["俊", "chun"],
  ["承", "cheng"], ["彥", "yen"], ["信", "hsin"], ["柏", "po"], ["偉", "wei"], ["健", "chien"], ["國", "kuo"], ["啓", "chi"],
  ["文", "wen"], ["博", "po"], ["宏", "hung"], ["嘉", "chia"], ["宇", "yu"], ["廷", "ting"], ["哲", "che"], ["書", "shu"],
  ["榮", "jung"], ["智", "chih"], ["翔", "hsiang"], ["豪", "hao"], ["銘", "ming"], ["德", "te"], ["維", "wei"], ["威", "wei"],
  ["宏", "hung"], ["怡", "yi"], ["雅", "ya"], ["佩", "pei"], ["佳", "chia"], ["欣", "hsin"], ["惠", "hui"], ["淑", "shu"],
  ["美", "mei"], ["靜", "ching"], ["宜", "yi"], ["婷", "ting"], ["琪", "chi"], ["琳", "lin"], ["瑜", "yu"], ["潔", "chieh"],
  ["芳", "fang"], ["敏", "min"], ["玉", "yu"], ["華", "hua"], ["慧", "hui"], ["貞", "chen"], ["君", "chun"], ["儀", "yi"],
  ["盈", "ying"], ["柔", "jou"], ["晴", "ching"], ["安", "an"], ["恩", "en"], ["慈", "tzu"], ["慈", "tzu"], ["宣", "hsuan"],
  ["凱", "kai"], ["翔", "hsiang"], ["倫", "lun"], ["杰", "chieh"], ["謙", "chien"], ["均", "chun"], ["皓", "hao"], ["誠", "cheng"],
  ["翰", "han"], ["昇", "sheng"], ["峰", "feng"], ["霖", "lin"], ["瑞", "jui"], ["寬", "kuan"], ["仁", "jen"], ["義", "yi"],
  ["禮", "li"], ["忠", "chung"], ["良", "liang"], ["清", "ching"], ["正", "cheng"], ["平", "ping"], ["和", "ho"], ["康", "kang"],
  ["順", "shun"], ["達", "ta"], ["慶", "ching"], ["祥", "hsiang"], ["吉", "chi"], ["福", "fu"], ["壽", "shou"], ["永", "yung"]
];

const ZHTW_FIRST_NAMES = [];
const seenTwFn = new Set();
for (let i = 0; ZHTW_FIRST_NAMES.length < 200 && i < 1000; i++) {
  const a = ZHTW_FIRST_SYL[i % ZHTW_FIRST_SYL.length];
  const b = ZHTW_FIRST_SYL[(i * 11 + 5) % ZHTW_FIRST_SYL.length];
  if (a[0] === b[0]) continue;
  const t = `${a[0]}${b[0]}`;
  if (seenTwFn.has(t)) continue;
  seenTwFn.add(t);
  ZHTW_FIRST_NAMES.push({ t, r: `${a[1]}${b[1]}` });
}

const ZHTW_EN_FIRST_NAMES = [
  "Albert", "Amanda", "Andrew", "Angela", "Anita", "Anthony", "Arthur", "Ashley", "Austin", "Barbara",
  "Beatrice", "Benjamin", "Bernard", "Betty", "Brandon", "Brenda", "Brian", "Bruce", "Calvin", "Carol",
  "Catherine", "Charles", "Charlotte", "Cheryl", "Chloe", "Christian", "Christine", "Claire", "Clara", "Colin",
  "Connie", "Cynthia", "Daniel", "David", "Dennis", "Derek", "Diana", "Donald", "Donna", "Doris",
  "Dorothy", "Douglas", "Edward", "Eileen", "Elaine", "Eleanor", "Elena", "Elizabeth", "Emily", "Emma",
  "Eric", "Ernest", "Esther", "Eugene", "Evelyn", "Fiona", "Florence", "Frances", "Francis", "Frank",
  "Gabriel", "Gary", "George", "Gerald", "Gloria", "Gordon", "Grace", "Gregory", "Hannah", "Harold",
  "Helen", "Henry", "Howard", "Irene", "Iris",
  "Abner", "Adolphus", "Alberic", "Albion", "Aldous", "Aloysius", "Alphonse", "Amadeus", "Anatole", "Anders",
  "Anselm", "Archibald", "Armand", "Arsenio", "Artemas", "Aurelius", "Balthazar", "Barnabas", "Bartholomew", "Basil",
  "Bastian", "Benedict", "Bertram", "Bevis", "Blaise", "Boniface", "Brendan", "Broderick", "Bruno", "Caius",
  "Casimir", "Cassian", "Cassius", "Cecil", "Chauncey", "Cicero", "Claudius", "Clement", "Clive", "Conan",
  "Cornelius", "Cosmo", "Crispin", "Cuthbert", "Cyprian", "Cyril", "Cyrus", "Damian", "Darius", "Demetrius",
  "Dermot", "Dietrich", "Dominic", "Duncan", "Dunstan", "Ebenezer", "Edric", "Egbert", "Eldon", "Elisha",
  "Eamonn", "Elroy", "Elwood", "Emanuel", "Emeric", "Emrys", "Enoch", "Ephraim", "Erasmus", "Errol",
  "Eustace", "Evander", "Everard", "Ewan", "Ferdinand", "Finbar", "Finian", "Flavian", "Florian", "Frederic",
  "Galen", "Gaspar", "Gaston", "Geoffrey", "Gerard", "Giles", "Godfrey", "Godwin", "Gordian", "Griffith",
  "Gunnar", "Gustav", "Hadrian", "Hannibal", "Heinrich", "Hendrik", "Herbert", "Herman", "Hieronymus", "Hilary",
  "Hiram", "Homer", "Horace", "Horatio", "Hubert", "Humphrey", "Ichabod", "Idris", "Igor", "Inigo",
  "Isidore", "Ivor", "Jabez", "Jedidiah", "Jeremiah", "Jethro", "Joachim", "Johannes", "Jonas", "Josiah",
  "Jude", "Julius", "Justus", "Kaspar", "Kenelm", "Kilian", "Konrad", "Lambert", "Lancelot", "Lazarus",
  "Lemuel", "Leonidas", "Leopold", "Lester", "Levi", "Linus", "Lionel", "Lorenzo", "Lothar", "Lucius",
  "Ludwig", "Luther", "Lyle", "Lyman", "Lysander", "Malachi", "Manfred", "Marcellus", "Marius", "Maximilian",
  "Melchior", "Merlin", "Mervyn", "Micah", "Milo", "Milton", "Mordecai", "Mortimer", "Moses", "Murdoch",
  "Myron", "Nathaniel", "Nehemiah", "Nestor", "Nicodemus", "Norbert", "Obadiah", "Octavius", "Olaf", "Oleg",
  "Orlando", "Orville", "Osmond", "Otis", "Otto", "Pascal", "Percival", "Peregrine", "Philemon", "Piers",
  "Adelaide", "Agatha", "Agnes", "Aileen", "Allegra", "Althea", "Anastasia", "Angelica", "Anthea", "Antonia",
  "Arabella", "Ariadne", "Athena", "Augusta", "Aurelia", "Aurora", "Beatrix", "Bernadette", "Bertha", "Beryl",
  "Blanche", "Brigid", "Candace", "Carlotta", "Cassandra", "Cecilia", "Christabel", "Clementine", "Colette", "Cordelia",
  "Cornelia", "Cressida", "Deirdre", "Delphine", "Desdemona", "Dolores", "Dorcas", "Drusilla", "Edwina", "Elspeth"
];

const ZHTW_CO_PREFIX = [
  ["臺聯", "Tailien", "tailien"], ["寶島", "Baodao", "baodao"], ["玉山", "Yushan", "yushan"],
  ["太魯", "Tailu", "tailu"], ["日月", "Jihyueh", "jihyueh"], ["淡水", "Danshui", "danshui"], ["鹿港", "Lukang", "lukang"],
  ["大甲", "Dajia", "dajia"], ["旗津", "Qijin", "qijin"], ["澎湖", "Penghu", "penghu"], ["蘭陽", "Lanyang", "lanyang"],
  ["關渡", "Guandu", "guandu"], ["陽明", "Yangming", "yangming"], ["東港", "Donggang", "donggang"], ["恆春", "Hengchun", "hengchun"],
  ["清水", "Qingshui", "qingshui"], ["美濃", "Meinong", "meinong"], ["北港", "Beigang", "beigang"], ["大溪", "Daxi", "daxi"],
  ["三峽", "Sanxia", "sanxia"], ["九份", "Jiufen", "jiufen"], ["平溪", "Pingxi", "pingxi"], ["鶯歌", "Yingge", "yingge"],
  ["竹南", "Zhunan", "zhunan"], ["頭份", "Toufen", "toufen"], ["苑裡", "Yuanli", "yuanli"], ["豐原", "Fengyuan", "fengyuan"],
  ["霧峰", "Wufeng", "wufeng"], ["員林", "Yuanlin", "yuanlin"], ["斗六", "Douliu", "douliu"], ["民雄", "Minxiong", "minxiong"],
  ["新營", "Xinying", "xinying"], ["麻豆", "Madou", "madou"], ["岡山", "Gangshan", "gangshan"], ["潮州", "Chaozhou", "chaozhou"],
  ["羅東", "Luodong", "luodong"], ["蘇澳", "Suao", "suao"], ["吉安", "Jian", "jian"], ["關山", "Guanshan", "guanshan"],
  ["池上", "Chishang", "chishang"], ["知本", "Zhiben", "zhiben"], ["金門", "Jinmen", "jinmen"], ["馬祖", "Mazu", "mazu"],
  ["南港", "Nangang", "nangang"], ["內湖", "Neihu", "neihu"], ["松山", "Songshan", "songshan"], ["信義", "Xinyi", "xinyi"],
  ["大安", "Daan", "daan"], ["中正", "Zhongzheng", "zhongzheng"], ["萬華", "Wanhua", "wanhua"], ["士林", "Shilin", "shilin"],
  ["北投", "Beitou", "beitou"], ["文山", "Wenshan", "wenshan"], ["板橋", "Banqiao", "banqiao"], ["中和", "Zhonghe", "zhonghe"],
  ["永和", "Yonghe", "yonghe"], ["新店", "Xindian", "xindian"], ["三重", "Sanchong", "sanchong"], ["新莊", "Xinzhuang", "xinzhuang"],
  ["林口", "Linkou", "linkou"], ["中壢", "Zhongli", "zhongli"], ["楊梅", "Yangmei", "yangmei"], ["竹北", "Zhubei", "zhubei"],
  ["竹東", "Zhudong", "zhudong"], ["西屯", "Xitun", "xitun"], ["南屯", "Nantun", "nantun"], ["北屯", "Beitun", "beitun"],
  ["安平", "Anping", "anping"], ["左營", "Zuoying", "zuoying"], ["鼓山", "Gushan", "gushan"]
];

const ZHTW_CO_MID = [
  ["精密", "Precision", "prec"], ["電子", "Electronics", "elec"], ["工業", "Industrial", "ind"],
  ["光電", "Optronics", "opto"], ["材料", "Materials", "mat"], ["航運", "Shipping", "ship"],
  ["工程", "Engineering", "eng"], ["生技", "Biotech", "bio"], ["資訊", "Systems", "sys"],
  ["機械", "Machinery", "mach"]
];

const ZHTW_CO_SUFFIXES = ["股份有限公司", "有限公司", "科技股份有限公司", "實業股份有限公司"];

const ZHTW_COMPANIES = [];
for (let i = 0; i < 140; i++) {
  const [pTw, pEn, pSlug] = ZHTW_CO_PREFIX[i % ZHTW_CO_PREFIX.length];
  const [mTw, mEn, mSlug] = ZHTW_CO_MID[(i + Math.floor(i / ZHTW_CO_PREFIX.length) * 3) % ZHTW_CO_MID.length];
  const suffix = ZHTW_CO_SUFFIXES[i % ZHTW_CO_SUFFIXES.length];
  ZHTW_COMPANIES.push({
    base: `${pTw}${mTw}`,
    suffix,
    en: `${pEn} ${mEn} Corp.`,
    domain: `${pSlug}-${mSlug}-tw.example.tw`
  });
}

const ZHTW_DEPT_MODIFIERS = [
  "北區業務", "中區業務", "南區業務", "海外營運", "精密製造", "半導體製程",
  "自動化控制", "材料驗證", "光電研發", "熱流分析", "機構設計", "能源系統",
  "環境安全", "供應鏈管理", "採購運籌", "生產製造", "設備工程", "製程整合",
  "品質保證", "工安衛生", "工業設計", "軟體系統", "網路維運", "資訊安全",
  "數據分析", "企業企劃", "投資評估", "法務合規", "財務會計", "稽核內控",
  "人力資源", "教育訓練", "總務行政", "公共事務", "品牌行銷", "通路開發",
  "策略客戶", "國際貿易", "客戶服務", "技術支援", "現場工程", "專案管理",
  "產品企劃", "標準認證", "智財專利", "文件管制", "檢測實驗", "試產中心",
  "組裝產線", "模具開發", "表面處理", "倉儲物流", "再生能源", "醫療器材",
  "軌道工程", "航太零件", "海洋科技", "智慧建築", "儀器校正", "化學分析",
  "聲學量測", "電源管理", "封裝測試", "可靠性驗證", "營運改善"
];

const ZHTW_DEPT_HEADS = [
  "事業部", "業務部", "研發部", "技術部", "工程部", "製造部", "生產部", "品保部",
  "品管部", "採購部", "運籌部", "行銷部", "營運部", "管理部", "總務部", "財務部",
  "稽核部", "法務部", "人資部", "企劃部", "資訊部", "維運部", "客服部", "支援部",
  "中心", "研發中心", "技術中心", "服務中心", "營運中心", "管理處", "辦公室", "研究室",
  "實驗室", "專案組", "工作小組", "課", "處", "室", "組", "廠"
];

const ZHTW_TITLE_MODIFIERS = [
  "資深", "高級", "首席", "主任", "主管", "特聘", "專任", "執行",
  "常務", "聯席", "代理", "見習", "助理", "副", "總", "北區",
  "中區", "南區", "海外", "集團", "專案", "業務", "技術", "研發",
  "工程", "製造", "生產", "品保", "工安", "採購", "運籌", "行銷",
  "營運", "總務", "財務", "稽核", "法務", "人資", "資訊", "數據",
  "產品", "設計", "顧問", "訓練", "認證"
];

const ZHTW_TITLE_HEADS = [
  "總監", "經理", "副理", "襄理", "主任", "專員", "助理", "代表",
  "工程師", "架構師", "分析師", "規劃師", "設計師", "研究員", "技術員", "檢驗員",
  "稽核師", "會計師", "律師", "翻譯師", "編輯", "講師", "訓練師", "協調員",
  "調度員", "採購員", "業務員", "客服員", "行政員", "專案經理", "產品經理", "技術總監",
  "營運總監", "財務總監", "行銷總監", "人資總監", "總工程師", "廠長", "副廠長", "處長",
  "副處長", "部長", "副部長", "課長", "組長", "領班", "督導", "顧問",
  "主委", "總幹事"
];

const ZHTW_BILINGUAL_TITLES = [
  "Senior Process Engineer", "Regional Sales Manager", "Quality Assurance Specialist", "Lead Mechanical Designer",
  "Principal Systems Analyst", "Operations Coordinator", "Technical Support Advisor", "Supply Chain Planner",
  "Financial Audit Specialist", "Corporate Legal Counsel", "Manufacturing Supervisor", "Research Lab Technician",
  "Procurement Specialist", "Safety Compliance Officer", "Automation Engineer", "Information Security Analyst",
  "Client Service Representative", "Training Program Instructor", "Product Planning Specialist", "Facilities Maintenance Lead",
  "International Trade Coordinator", "Materials Testing Engineer", "Logistics Operations Analyst", "Calibration Specialist",
  "Packaging Design Engineer", "Environmental Health Officer", "Software Systems Developer", "Network Operations Specialist",
  "Brand Communications Planner", "Human Resources Coordinator", "Equipment Reliability Engineer", "Production Scheduling Lead",
  "Vendor Relations Specialist", "Documentation Control Editor", "Industrial Ergonomics Advisor", "Instrumentation Technician",
  "Warehouse Operations Supervisor", "Cost Estimation Analyst", "Customer Success Coordinator", "Acoustic Testing Specialist",
  "Thermal Engineering Lead", "Cleanroom Operations Officer", "Field Service Technician", "Patent Research Analyst",
  "Inventory Control Specialist", "Assembly Line Supervisor", "Optical Systems Engineer", "Standards Compliance Advisor",
  "Commercial Contracts Specialist", "Business Planning Analyst"
];

const ZHTW_SLOGANS = [
  "精實製造，守護每份託付", "以可靠工程技術服務產業", "專注精密量測與自動化方案", "嚴謹驗證確保產品一貫品質",
  "節能減碳推動永續工業發展", "紮實工藝打造高耐用工業設備", "傾聽現場需求持續技術革新", "連結研發實驗與量產的橋樑",
  "穩健營運協助產業鏈升級", "高標準品保建立長期信賴", "用心打磨每項關鍵零組件", "高效協作創造持久產業價值",
  "持續研發提升產線運作效率", "可靠交期與完整售後技術支援", "專業團隊支援大型系統建置", "堅守品質承諾服務國際客戶",
  "科學管理打造現代化智慧工廠", "以精準數據優化整體製程", "安全環保融入日常製造流程", "注重細節成就穩定產品體驗",
  "深耕基礎材料與製程技術", "彈性客製滿足多元產業應用", "誠信合作共創穩健供應生態", "以實務工程能力解決難題",
  "確保每台設備發揮最佳效能", "追求零缺點的嚴格製造標準", "立足臺灣服務亞太產業市場", "長年技術累積贏得業界肯定",
  "務實創新推動製造業數位轉型", "即時技術服務維持產線順暢", "智慧感測守護廠區作業安全", "匠心精神傳承精密加工工藝",
  "精準校正支援科研與量測", "全流程追溯確保出貨一致性", "開放協作打造韌性供應鏈"
];

const ZHTW_DISTRICTS = [
  ["臺北市信義區松仁路", "89號", "+886 2 "], ["臺北市大安區敦化南路二段", "216號", "+886 2 "],
  ["臺北市中山區南京東路三段", "131號", "+886 2 "], ["臺北市松山區民生東路四段", "133號", "+886 2 "],
  ["臺北市內湖區瑞光路", "478號", "+886 2 "], ["臺北市南港區經貿二路", "188號", "+886 2 "],
  ["臺北市中正區忠孝西路一段", "66號", "+886 2 "], ["臺北市大同區承德路一段", "17號", "+886 2 "],
  ["新北市板橋區縣民大道二段", "7號", "+886 2 "], ["新北市新店區北新路三段", "207號", "+886 2 "],
  ["新北市中和區連城路", "268號", "+886 2 "], ["新北市汐止區新台五路一段", "93號", "+886 2 "],
  ["桃園市中壢區高鐵站前西路一段", "268號", "+886 3 "], ["桃園市桃園區中正路", "1088號", "+886 3 "],
  ["桃園市蘆竹區南崁路一段", "83號", "+886 3 "], ["新竹市東區公道五路二段", "120號", "+886 3 "],
  ["新竹市東區光復路二段", "295號", "+886 3 "], ["新竹縣竹北市光明六路東一段", "246號", "+886 3 "],
  ["臺中市西屯區臺灣大道三段", "658號", "+886 4 "], ["臺中市南屯區公益路二段", "51號", "+886 4 "],
  ["臺中市北屯區文心路四段", "875號", "+886 4 "], ["臺中市西區民權路", "239號", "+886 4 "],
  ["臺中市北區雙十路二段", "99號", "+886 4 "], ["臺中市大雅區中清路三段", "882號", "+886 4 "],
  ["高雄市前鎮區中華五路", "789號", "+886 7 "], ["高雄市苓雅區四維三路", "6號", "+886 7 "],
  ["高雄市鼓山區明誠三路", "693號", "+886 7 "], ["高雄市左營區博愛二路", "366號", "+886 7 "],
  ["高雄市三民區九如一路", "502號", "+886 7 "], ["高雄市楠梓區加昌路", "600號", "+886 7 "],
  ["香港中環皇后大道中", "99號", "+852 "], ["香港灣仔港灣道", "18號", "+852 "],
  ["香港九龍尖沙咀廣東道", "25號", "+852 "], ["香港九龍觀塘巧明街", "100號", "+852 "],
  ["香港新界沙田科學園科技大道西", "12號", "+852 "], ["香港銅鑼灣軒尼詩道", "500號", "+852 "],
  ["臺南市東區中華東路三段", "332號", "+886 2 "], ["臺南市安平區永華路二段", "248號", "+886 2 "],
  ["臺南市永康區中華路", "145號", "+886 2 "], ["臺南市新市區南科三路", "18號", "+886 2 "],
  ["基隆市仁愛區仁一路", "265號", "+886 2 "], ["宜蘭縣羅東鎮純精路二段", "112號", "+886 3 "],
  ["苗栗縣竹南鎮科專七路", "88號", "+886 3 "], ["彰化縣彰化市中山路二段", "416號", "+886 4 "],
  ["嘉義市西區中山路", "528號", "+886 4 "], ["屏東縣屏東市中正路", "312號", "+886 7 "],
  ["花蓮縣花蓮市中山路", "458號", "+886 3 "], ["臺東縣臺東市新生路", "169號", "+886 7 "],
  ["臺北市士林區中山北路五段", "698號", "+886 2 "], ["臺北市北投區大業路", "166號", "+886 2 "],
  ["新北市三重區重新路五段", "609號", "+886 2 "], ["新北市新莊區思源路", "555號", "+886 2 "],
  ["桃園市龜山區文化一路", "86號", "+886 3 "], ["新竹市北區北大路", "282號", "+886 3 "],
  ["臺中市豐原區圓環東路", "398號", "+886 4 "], ["高雄市鳳山區光復路二段", "132號", "+886 7 "],
  ["香港太古英皇道", "979號", "+852 "], ["香港九龍旺角彌敦道", "655號", "+852 "]
];

const ZHTW_BUILDINGS = [
  "松仁商業大樓", "敦南金融廣場", "南京經貿大樓", "民生科技中心", "內科企業總部", "南港軟體園區",
  "站前商業大樓", "承德辦公中心", "板橋經貿廣場", "北新科技大樓", "中和產業中心", "汐止遠東大樓",
  "青埔商務大樓", "桃園金融大樓", "南崁經貿中心", "公道五科技樓", "光復商業廣場", "竹北生醫大樓",
  "臺灣大道大樓", "公益商業中心", "文心企業廣場", "民權商辦大樓", "雙十辦公大樓", "大雅科技園區",
  "軟體園區大樓", "四維經貿中心", "農十六商辦", "巨蛋商務中心", "九如企業大樓", "楠梓產業中心",
  "皇后商業中心", "灣仔會議大樓", "海港商貿大樓", "觀塘工業大廈", "科學園研發樓", "銅鑼灣商廈",
  "巴克禮商辦", "安平市政大樓", "永康經貿中心", "南科研發大樓", "仁愛商務中心", "羅東企業大樓",
  "竹南科技園區", "彰化商辦大樓", "嘉義經貿中心", "屏東商務大樓", "花蓮商業中心", "臺東經貿樓",
  "士林商辦中心", "北投科技大樓", "湯城企業園區", "副都心商辦", "林口工四中心", "北大商務大樓",
  "豐原經貿中心", "鳳山行政商辦", "太古商貿中心", "旺角商業大樓"
];

const ZHTW_MOB_PRES = ["+886 912-", "+886 922-", "+886 933-", "+886 955-", "+886 988-"];

const ZHTW_ADDRESSES = ZHTW_DISTRICTS.map(([street, num, telPre], i) => {
  const floor = `${4 + (i % 15)}樓之${1 + (i % 6)}`;
  return {
    line1: `${street}${num}`,
    line2: `${ZHTW_BUILDINGS[i]} ${floor}`,
    telPre,
    mobPre: ZHTW_MOB_PRES[i % ZHTW_MOB_PRES.length]
  };
});

module.exports = {
  ja: {
    lastNames: JA_LAST_NAMES,
    firstNames: JA_FIRST_NAMES,
    companies: JA_COMPANIES,
    deptModifiers: JA_DEPT_MODIFIERS,
    deptHeads: JA_DEPT_HEADS,
    titleModifiers: JA_TITLE_MODIFIERS,
    titleHeads: JA_TITLE_HEADS,
    bilingualTitles: JA_BILINGUAL_TITLES,
    slogans: JA_SLOGANS,
    addresses: JA_ADDRESSES
  },
  en: {
    lastNames: EN_LAST_NAMES,
    firstNames: EN_FIRST_NAMES,
    middleInitials: EN_MIDDLE_INITIALS,
    companies: EN_COMPANIES,
    deptModifiers: EN_DEPT_MODIFIERS,
    deptHeads: EN_DEPT_HEADS,
    titleModClasses: {
      lone: EN_LONE_LEADS,
      dict: EN_DICT_LEADS,
      func: EN_FUNC_LEADS,
      level: EN_LEVEL_LEADS
    },
    titleModWeights: {
      lone: 0.46,
      dict: 0.34,
      func: 0.10,
      level: 0.10
    },
    titleHeads: EN_HEADS_ALL,
    slogans: EN_SLOGANS,
    addresses: EN_ADDRESSES
  },
  "zh-CN": {
    lastNames: ZHCN_LAST_NAMES,
    firstNames: ZHCN_FIRST_NAMES,
    enFirstNames: ZHCN_EN_FIRST_NAMES,
    companies: ZHCN_COMPANIES,
    deptModifiers: ZHCN_DEPT_MODIFIERS,
    deptHeads: ZHCN_DEPT_HEADS,
    titleModifiers: ZHCN_TITLE_MODIFIERS,
    titleHeads: ZHCN_TITLE_HEADS,
    bilingualTitles: ZHCN_BILINGUAL_TITLES,
    slogans: ZHCN_SLOGANS,
    addresses: ZHCN_ADDRESSES
  },
  "zh-TW": {
    lastNames: ZHTW_LAST_NAMES,
    firstNames: ZHTW_FIRST_NAMES,
    enFirstNames: ZHTW_EN_FIRST_NAMES,
    companies: ZHTW_COMPANIES,
    deptModifiers: ZHTW_DEPT_MODIFIERS,
    deptHeads: ZHTW_DEPT_HEADS,
    titleModifiers: ZHTW_TITLE_MODIFIERS,
    titleHeads: ZHTW_TITLE_HEADS,
    bilingualTitles: ZHTW_BILINGUAL_TITLES,
    slogans: ZHTW_SLOGANS,
    addresses: ZHTW_ADDRESSES
  }
};
