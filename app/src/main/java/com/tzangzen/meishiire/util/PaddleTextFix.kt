package com.tzangzen.meishiire.util

import com.tzangzen.meishiire.OcrLine

object PaddleTextFix {

    private val MAP: Map<Char, Char> = mapOf(
        '专' to '専', '业' to '業', '东' to '東', '书' to '書', '产' to '産',
        '值' to '値', '关' to '関', '兴' to '興', '创' to '創', '别' to '別',
        '务' to '務', '动' to '動', '华' to '華', '协' to '協', '厅' to '庁',
        '员' to '員', '团' to '団', '圆' to '園', '场' to '場', '实' to '実',
        '对' to '対', '层' to '層', '岛' to '島', '师' to '師', '带' to '帯',
        '库' to '庫', '开' to '開', '总' to '総', '戶' to '戸', '户' to '戸',
        '术' to '術', '机' to '機', '构' to '構', '查' to '査', '济' to '済',
        '爱' to '愛', '环' to '環', '现' to '現', '產' to '産', '电' to '電',
        '种' to '種', '积' to '積', '级' to '級', '纸' to '紙', '经' to '経',
        '统' to '統', '网' to '網', '肠' to '腸', '脑' to '脳', '药' to '薬',
        '营' to '営', '补' to '補', '视' to '視', '计' to '計', '认' to '認',
        '记' to '記', '设' to '設', '证' to '証', '话' to '話', '课' to '課',
        '贝' to '貝', '财' to '財', '货' to '貨', '质' to '質', '贩' to '販',
        '购' to '購', '贷' to '貸', '贸' to '貿', '费' to '費', '赁' to '賃',
        '资' to '資', '车' to '車', '软' to '軟', '辖' to '轄', '钢' to '鋼',
        '钱' to '銭', '铁' to '鉄', '铃' to '鈴', '银' to '銀', '锦' to '錦',
        '镇' to '鎮', '长' to '長', '门' to '門', '间' to '間', '阳' to '陽',
        '阴' to '陰', '阶' to '階', '际' to '際', '陆' to '陸', '险' to '険',
        '页' to '頁', '项' to '項', '顺' to '順', '须' to '須', '预' to '預',
        '领' to '領', '题' to '題', '馆' to '館', '马' to '馬', '验' to '験',
        '鱼' to '魚', '鸟' to '鳥', '鹤' to '鶴', '齐' to '斉', '龙' to '竜',
        '豐' to '豊', '惠' to '恵', '增' to '増', '麴' to '麹', '涉' to '渉',
        '壳' to '売',
        '營' to '営', '專' to '専', '德' to '徳', '每' to '毎',
        '殼' to '殻', '鹰' to '鷹', '鸭' to '鴨', '凑' to '湊', '會' to '会'
    )

    private val KANA2: Map<Char, Char> = mapOf(
        '一' to 'ー', '力' to 'カ', '夕' to 'タ', '八' to 'ハ',
        '口' to 'ロ', '二' to 'ニ', '工' to 'エ', '卜' to 'ト'
    )

    private val KANA_FIXES: List<Pair<Regex, String>> = listOf(
        Regex("デイ") to "ディ",
        Regex("フイ") to "フィ",
        Regex("ピル") to "ビル",
        Regex("ピジ") to "ビジ",
        Regex("([シジチ])ヤ") to "\$1ャ",
        Regex("ジエ") to "ジェ",
        Regex("ロボテイ") to "ロボティ",
        Regex("シテイ") to "シティ",
        Regex("キヤリ") to "キャリ",
        Regex("フエロ") to "フェロ",
        Regex("ブロジェ") to "プロジェ",
        Regex("(原子|電|水|動|能|協|努|圧|火|風|戦|勢|活|魅|労|権|磁|腕|馬|武|兵)カ") to "\$1力",
        Regex("夕ワ") to "タワ",
        Regex("(?<=[ァ-ヶ])一(?![一-龥0-9])") to "ー"
    )

    private val LEX: List<String> = listOf("カンパニー", "スペシャリスト", "エキスパート", "イノベーション", "マネージャー", "マネジメント", "プロジェクト", "グループ", "ソリューション", "システム", "テクノロジー", "エンジニアリング", "コンサルタント", "コンサルティング", "サービス", "ビジネス", "マーケティング", "セールス", "ディレクター", "プロダクト", "プラットフォーム", "ホールディングス", "インターナショナル", "グローバル", "コーポレーション", "コーポレート", "カスタマー", "インフラ", "ネットワーク", "セキュリティ", "ソフトウェア", "ハードウェア", "デジタル", "ビルディング", "センター", "ジャパン", "パートナー", "オペレーション", "ファイナンス", "アドバイザー", "ストラテジー", "エグゼクティブ", "ディビジョン", "セグメント", "ライフサイエンス", "メディカル", "ヘルスケア", "エネルギー", "オープン", "ロボティクス", "アシスタント", "アドミニストレーション", "プロフェッショナル", "ファンクション", "ビジョン", "コミュニケーション", "マテリアル", "インダストリー", "ファクトリー", "ファシリティ", "リサーチ", "デベロップメント", "ディベロップメント", "アプリケーション", "インフォメーション", "ストレージ", "クラウド", "オートメーション", "パワートレイン", "エレクトロニクス", "モビリティ", "アライアンス", "ライセンス", "コンプライアンス", "ガバナンス", "サステナビリティ", "ダイバーシティ", "ジェネラル", "スーパーバイザー", "コーディネーター", "プリンシパル", "アーキテクト", "プログラム", "サポート", "シビック", "プレステージ", "ヒューム", "エスペック", "コンポーネント", "マシンツール")

    private val CONF_GROUPS = listOf("ハバパ", "ヘベペ", "ホボポ", "ヒビピ", "フブプ", "ツッ", "ヤャ", "ユュ", "ヨョ", "シジ")

    /** 单字替换变体 → 正确词；变体指向两个不同词、或本身就是词表里的词，则丢弃。 */
    private val VARIANTS: Map<String, String> by lazy {
        val conf = HashMap<Char, String>()
        for (g in CONF_GROUPS) for (c in g) conf[c] = g
        val map = HashMap<String, String>()
        val amb = HashSet<String>()
        for (w in LEX) {
            for (i in w.indices) {
                val group = conf[w[i]] ?: continue
                for (a in group) {
                    if (a == w[i]) continue
                    val v = w.substring(0, i) + a + w.substring(i + 1)
                    val old = map[v]
                    if (old != null && old != w) amb.add(v)
                    map[v] = w
                }
            }
        }
        val lexSet = LEX.toHashSet()
        map.filterKeys { it !in amb && it !in lexSet }
    }

    private val VARIANT_REGEX: Regex by lazy {
        Regex(VARIANTS.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) })
    }

    private val POST_FIXES: List<Pair<Regex, String>> = listOf(
        Regex("(?<=[ァ-ヶー])卜") to "ト",
        Regex("第ニ") to "第二",
        Regex("丁日") to "丁目",
        Regex("(?<=[ァ-ヶ])[-‐−](?=[ァ-ヶ])") to "ー",
        Regex("IS0(?=\\d{4})") to "ISO",
        Regex("(?<=[A-Z])\\|(?=[^A-Za-z0-9])") to "I",
        Regex("(?<=[ァ-ヶ])口(?=[一-龥])") to "ロ",
        Regex("(?<=[北南東西])ロ(?=ビ)") to "口",
        Regex("取籍役") to "取締役",
        Regex("糕式会社") to "株式会社",
        Regex("事菜") to "事業",
        Regex("事[XxＸ×]部") to "事業部",
        Regex("塚[1１lI|]{1,2}(?=本町)") to "塚口",
        Regex("マネーシャー") to "マネージャー",
        Regex("(?<![ァ-ヶー])[ブプ]ループ(?![ァ-ヶ])") to "グループ",
        Regex("(?<=[ァ-ヶ])一(?=[課室推])") to "ー",
        Regex("戦路") to "戦略",
        Regex("富土通") to "富士通",
        Regex("ラステム") to "システム",
        Regex("(?<=[ァ-ヶ])9(?=[ァ-ヶ])") to "タ",
        Regex("しR(?=[ァ-ヶ])") to "UR",
        Regex("(?<=@[A-Za-z0-9.-]{1,60}\\.(?:jp|com|net|org|cn))(?=URL|Web|HP|http)") to " ",
        Regex("(?<=\\d)(?=www\\.)") to " ",
        Regex("(?<=\\.(?:jp|com|net|org|cn))(?=www\\.)") to " ",
        Regex("(?<=[A-Za-z0-9]),(?=[A-Za-z0-9._-]*@)") to ".",
        Regex("(?<=@[A-Za-z0-9.-]{0,60}),(?=[A-Za-z0-9])") to ".",
        Regex("(?<=@[A-Za-z0-9.-]{1,60}\\.co)-(?=[A-Za-z]{2}(?![A-Za-z]))") to ".",
        Regex("\\.co\\.ip(?![A-Za-z])") to ".co.jp",
        Regex("(?<=@[A-Za-z0-9.-]{1,60}\\.co)ip(?![A-Za-z])") to "jp",
        Regex("(?<=https?)[.\\sw]?(?=//)") to ":",
        Regex("\\.coip(?![A-Za-z])") to ".co.jp",
        Regex("@gmailcom") to "@gmail.com",
        Regex("@sel\\.co") to "@sei.co",
        Regex("[lI](?=\\d[A-Za-z0-9._-]*@)") to "1",
        Regex("(?<=\\d)[lI](?=[A-Za-z0-9._-]*@)") to "1",
        Regex("(?<=[a-z])O(?=\\d[A-Za-z0-9._-]*@)") to "0",
        Regex("携帶") to "携帯"
    )

    private fun isKatakanaZone(c: Char): Boolean = c in '\u30A0'..'\u30FF'

    private fun fixLine(text: String): String {
        if (text.isEmpty()) return text
        val chars = CharArray(text.length) { i -> MAP[text[i]] ?: text[i] }
        for (i in chars.indices) {
            val rep = KANA2[chars[i]] ?: continue
            if (i > 0 && isKatakanaZone(chars[i - 1]) &&
                (i == chars.lastIndex || isKatakanaZone(chars[i + 1]))
            ) {
                chars[i] = rep
            }
        }
        var s = String(chars)
        for ((re, to) in KANA_FIXES) s = re.replace(s, to)
        s = VARIANT_REGEX.replace(s) { VARIANTS.getValue(it.value) }
        for ((re, to) in POST_FIXES) s = re.replace(s, to)
        return s
    }

    private val KATAKANA_CORP_NAME_RE = Regex("^[ァ-ヶー・]{4,}$")

    private fun mergeJvLines(lines: List<OcrLine>): List<OcrLine> {
        val out = ArrayList<OcrLine>(lines.size)
        var i = 0
        while (i < lines.size) {
            val a = lines[i]
            val aTrim = a.text.trim()
            if (i + 2 < lines.size) {
                val b = lines[i + 1]
                val c = lines[i + 2]
                val bTrim = b.text.trim()
                val cTrim = c.text.trim()
                if ((aTrim == "株式" || aTrim == "有限") &&
                    bTrim == "会社" &&
                    kotlin.math.abs(a.left - b.left) <= 20 &&
                    b.top - a.bottom <= 0 &&
                    a.height > 0 && b.height > 0 && c.height > 0 &&
                    c.height.toDouble() >= 1.5 * maxOf(a.height, b.height) &&
                    c.left >= a.right - 15 &&
                    c.top <= b.bottom && c.bottom >= a.top
                ) {
                    out.add(
                        OcrLine(
                            text = aTrim + bTrim + cTrim,
                            left = minOf(a.left, b.left, c.left),
                            top = minOf(a.top, b.top, c.top),
                            right = maxOf(a.right, b.right, c.right),
                            bottom = maxOf(a.bottom, b.bottom, c.bottom),
                            charBoxes = null
                        )
                    )
                    i += 3
                    continue
                }
            }
            if (i + 1 < lines.size) {
                val b = lines[i + 1]
                val bTrim = b.text.trim()
                if ((bTrim == "株式会社" || bTrim == "有限会社" || bTrim == "合同会社") &&
                    KATAKANA_CORP_NAME_RE.matches(aTrim) &&
                    a.height > 0 && b.height > 0 &&
                    maxOf(a.height, b.height).toDouble() / minOf(a.height, b.height) <= 1.5 &&
                    kotlin.math.abs(a.left - b.left) <= 30 &&
                    b.top - a.bottom <= maxOf(a.height, b.height)
                ) {
                    out.add(
                        OcrLine(
                            text = aTrim + bTrim,
                            left = minOf(a.left, b.left),
                            top = minOf(a.top, b.top),
                            right = maxOf(a.right, b.right),
                            bottom = maxOf(a.bottom, b.bottom),
                            charBoxes = null
                        )
                    )
                    i += 2
                    continue
                }
            }
            out.add(a)
            i++
        }
        return out
    }

    fun fix(lines: List<OcrLine>): List<OcrLine> {
        if (PaddleLangJudge.judge(lines.joinToString("\n") { it.text }) != "ja") return lines
        return mergeJvLines(lines.map { line -> line.copy(text = fixLine(line.text)) })
    }
}
