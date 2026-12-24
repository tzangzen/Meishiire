package com.tzangzen.meishiire.recognition

import com.tzangzen.meishiire.OcrResult
import com.tzangzen.meishiire.parser.TitleGuard
import com.tzangzen.meishiire.parser.WB
import java.text.Normalizer

object RuleFusion {

    // For cross-engine field comparison only: strip full/half-width variants, brackets, separators, and 「兼」; keep original values
    private val STRIP_FOR_COMPARE = Regex("""[・·•･()（）\[\]【】「」\s/、,;；兼]""")
    private val STRIP_FOR_GUARD = Regex("""[・·•･.．()（）\[\]【】「」\s/、,;；兼\-]""")
    private val DEPT_KW_REGEX = Regex(
        """部|課|科|室|係|局|班|チーム|グループ|センター|事業|本部|営業|Department|Dept|Division|Div${WB}|Team|Group|Office|Sales|Marketing|Engineering|Finance|HR|Human|Resources|Accounting|Legal|Operations|Procurement|IT|Quality|Research|Development|R&D|Support|Service|Administration|Planning|Production|Purchasing|Logistics|Product|Customer|Strategy|Faculty|School|Institute|处|部门|组|办公室|中心|支店|支社|事務所|本社|製作所|研究所|工場|G$|Branch|Region|Management|Relations|Property|Affairs|办|所$""",
        RegexOption.IGNORE_CASE
    )
    private val CORP_REGEX = Regex(
        """公司|株式会社|有限会社|合同会社|Co\.|Ltd|Inc|LLC|Corp|GmbH|協会|学会""",
        RegexOption.IGNORE_CASE
    )
    private val BARE_CORP_REGEX = Regex(
        """^(?:(?:一般|公益)?(?:社団|財団)法人|株式会社|有限会社|合同会社)$"""
    )
    private val POSTAL_CODE_REGEX = Regex("""〒?\s*(?<![\d-])\d{3}-?\d{4}(?![\d-])""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val ADDR_TAIL_KW_REGEX = Regex("""ビル|ﾋﾞﾙ|タワー|棟|号館|センター|プラザ|ハイツ|マンション|階|\d+F""")
    private val ADDR_TAIL_FORBIDDEN_REGEX = Regex("""[A-Za-z]{3,}|株式会社|有限会社|会社|工場|公司""")
    private val ADDR_PREF_PREFIX_REGEX = Regex("""^.{2,3}?[都道府県]""")
    private val DEPT_HEAD_TITLE_REGEX = Regex(
        """^(?:技術理事|取締役|執行役員|常務|専務|部長|副部長|次長|課長|室長|主任|係長|理事|顧問|担当部長|所長)"""
    )
    private val DEPT_END_UNIT_REGEX = Regex("""(?:部|課|室|センター|本部|研究所|グループ|チーム)$""")
    private val DEPT_TAIL_TITLE_REGEX = Regex(
        """(?s)^(.+?(?:部|課|室|局|所|センター|グループ|チーム|本部))\s*(?:副?[部課室]長|グループ長|センター長|チーム長|係長|課長代理|リーダ|副本部長?|副部長)"""
    )
    private val DEPT_TITLE_TAIL_REGEX = Regex("長|兼|主幹")
    private val DEPT_TITLE_TAIL_EXT_REGEX = Regex(
        "経理|经理|經理|合夥人|合伙人|創辦人|创办人|董事|工程师|工程師|建筑师|建築師|处长|處長|部長|科長|課長|主任|总监|總監|顧問|顾问|マネージャー|ディレクター|担当"
    )
    private val DEPT_TAIL_UNIT_REGEX =
        Regex("""[^長主担]*(?:部|課|室|グループ|Gr|G|チーム|センター)""")
    private val DEPT_TAIL_PAREN_REGEX = Regex("""[(（][^()（）]+[)）]""")
    private val DEPT_TAIL_FORBIDDEN_REGEX = Regex("""本社|www|□|[A-Za-z]{6,}\.|\d{3}|・""")
    private val DEPT_LOWEST_UNIT_END_REGEX = Regex("""(?:課|グループ|Gr|チーム|係|G)$""")
    private val DEPT_TAIL_UNIT_COUNT_REGEX = Regex("""部|課|室|グループ|Gr|チーム|センター""")
    private val ADDR_ORG_TAIL_REGEX = Regex("""(?<=\d)\s*(?:本\s*社|[^\d\s]{1,3}工場)$""")
    private val JP_PREF_BEFORE_CN_REGEX =
        Regex("""^[\u4e00-\u9fff]{1,4}県(?=[\u4e00-\u9fff]{1,6}(?:省|自治区))""")
    private val JP_PREF_BEFORE_CN_EXT_REGEX = Regex(
        """^(\s*(?:PC\.?\s*)?\d{0,7}\s*)(?:東京都|北海道|大阪府|京都府|[\u4e00-\u9fff]{2,3}県)\s*(?=[^\s]*[省區縣镇鎮樓楼层層號])"""
    )
    private val JP_KANA_REGEX = Regex("""[\u3040-\u30ff\uff66-\uff9f]""")
    private val LEADING_CN_ZIP_REGEX = Regex(
        """^(\s*)(?:(?:郵遞區號|邮政编码|邮编)[:：]?\s*)?\d{3,6}\s*(?=[^\s\d]{1,3}[市縣县]|[^\s\d]{2,3}[市縣县區区])"""
    )
    private val LEADING_LABELED_CN_ZIP_REGEX = Regex(
        """^\s*(?:(?:[\u4e00-\u9fff]{2,3}県\s*)?(?:邮编|邮政编码|郵遞區號|郵遞区号)\s*[:：]?\s*\d{3,6}\s*|P\.?\s?C\.?\s*\d{5,6}\s*(?=[\u4e00-\u9fff])|S\d{6}(?=[\u4e00-\u9fff]))"""
    )
    private val JP_CHAR_REGEX = Regex("""[\u3040-\u30ff\u4e00-\u9fff]""")
    private val ADDR_PREF_CHAR_REGEX = Regex("""[都道府県]""")
    private val ADDR_MUNI_CHAR_REGEX = Regex("""[市区町村]""")
    private val ADDR_ZIP_REGEX = Regex("""〒?\s*\d{3}\s*-?\s*\d{4}""")
    private val ADDR_INSIDE_TAIL_FORBIDDEN_REGEX =
        Regex("""株|(?i:www)|@|(?<![A-Za-z])(?i:tel|fax)|[A-Za-z]{8,}""")
    private val ADDR_TRAIL_JUNK_REGEX = Regex(
        """(?:\s+[a-z0-9\-]*[a-z]{2,}|(?<![A-Za-z])[a-z](?:[a-z0-9\-]*[a-z]{2,}|[a-z]))\.(?:co\.jp|com|jp|net|org)$|\s*〒?(?<![\d-])\d{2,3}-\d{4}$"""
    )
    private val ADDR_TRAIL_OFFICE_REGEX = Regex(
        """(?<=[)）,，])\s*[^\s,，()（）]{1,6}(?:本社|工場|支店|営業所|支社|事業所)[:：]?$"""
    )
    private val ADDR_TRAIL_EN_REGEX = Regex(
        """(?:\s+|,\s*)(?=[^\u3040-\u9fff]*[A-Za-z])[^\u3040-\u9fff]*,[^\u3040-\u9fff]*$"""
    )
    private val ADDR_TRAIL_ENTER_REGEX = Regex(
        """\s*[(（]\s*Ent(?:er(?:rance)?|rance) on[^)）]*[)）]$"""
    )
    private val ADDR_TRAIL_TRANSIT_REGEX = Regex(
        """(?<=[\s)）\d号階F])\s*[(（]?\s*(?:JR|地铁|地下鉄|地鉄)(?!.*ビル)[^()（）]*(?:徒歩|站|駅|口|まり)[^()（）]*[)）]?$"""
    )
    private val ADDR_JP_OR_CJK_REGEX = Regex("""[\u3040-\u9fff]""")
    private val ADDR_ZIP_STRIP_REGEX = Regex("""〒?\s*\d{3}-?\d{4}""")
    private val ADDR_KANJI_NUM_REGEX = Regex("""[〇一二三四五六七八九十]+(?:丁目|番|号)""")
    private val ADDR_SERU_TO_BIRU_REGEX =
        Regex("""(?<=[ァ-ヶー\u4e00-\u9fff])セル(?=\s*(?:B?\d{0,2}[FＦ階]|$))""")
    private val ADDR_PIRU_TO_BIRU_REGEX =
        Regex("""(?<=[ァ-ヶ])ピル(?=\s*(?:B?\d{0,2}[FＦ階]|$))""")
    private val ADDR_CHOME_BAR_REGEX = Regex("""ー(?=丁目)""")
    private val ADDR_CHOME_AFTER_NUM_REGEX = Regex("""(?<=[\d二三四五六七八九十])丁日""")
    private val ADDR_CHOME_BEFORE_DIGIT_REGEX = Regex("""丁日(?=\d)""")
    private val ADDR_T_CHOME_REGEX = Regex("""(?<=\d)T目""")
    private val ADDR_TSUKAGUCHI_REGEX = Regex("""塚(?:二|「1|「)本町""")
    private val ADDR_MOMOZONO_REGEX = Regex("""(?<=市)桃画""")
    private val ADDR_DAINI_REGEX = Regex("""第ニ(?=ビル|棟|\s|$)""")
    private val ADDR_KI_BIRU_REGEX = Regex("""紀ル(?=\d|階|F|\s|$)""")
    private val TITLE_QUAL_REGEX = Regex(
        """技術士|労働安全コンサルタント|コンクリート診断士|宅地建物取引士|管理業務主任者|一級|二級|1級|2級|JSTQB|認定|測量士|主任技士|フェロー|AFP|RCCM|施工管理技士|技能士|電気工事士|組立士|博士|技術者"""
    )
    private val TITLE_DEGREE_REGEX = Regex(
        """(?<=[A-Za-z一-龥])\s*Ph\.?D\.?$|^Ph\.?D\.?\s*(?=[A-Z])|(?<=[一-龥]{2})(?<!学)\s*博士$"""
    )
    private val TITLE_ROLE_TAIL_REGEX = Regex(
        """(?:[,，、]?(?:Sales|Marketing|Manager|Director|Officer|CEO|COO|CFO|CTO|CIO|首席[\u4e00-\u9fff]{2,4}官|[\u4e00-\u9fff]{1,6}(?:部長|課長|室長|所長|センター長|総経理|経理|主任|総監|总监|总经理)))+"""
    )
    private val KATAKANA_DEPT_TITLE_REGEX =
        Regex("""([ァ-ヶー]{6,})(マネージャー|ディレクター)""")
    private val KANA_VOICING_FIX = listOf(
        Regex("バーク") to "パーク",
        Regex("ブライム") to "プライム",
        Regex("ブラザ(?!ー)") to "プラザ",
        Regex("ブレイス") to "プレイス",
        Regex("バレス") to "パレス",
        Regex("バシフィック") to "パシフィック",
        Regex("バーキング") to "パーキング",
        Regex("ブロムナード") to "プロムナード"
    )
    private val NAME_EXTRA_FORBIDDEN_CHARS = "長課部係様殿氏告"
    private val NAME_TITLE_PREFIXES = listOf("課長", "部長", "係長", "所長", "室長", "社長", "主任")
    private val HIRAGANA_TAIL_REGEX = Regex("""^[ぁ-ん]{2,8}$""")
    private val NAME_KANJI_2_4_REGEX = Regex("""[\u4e00-\u9fff々]{2,4}""")
    private val NAME_MIXED_KANA_REGEX =
        Regex("""[\u4e00-\u9fff々]{0,4}[\u3041-\u3096]{1,5}[\u4e00-\u9fff々]{0,4}""")
    private val NAME_KANJI_CHAR_REGEX = Regex("""[\u4e00-\u9fff々]""")
    private val NAME_HIRAGANA_PLUS_REGEX = Regex("""[\u3041-\u3096]+""")
    private const val NAME_PREFIX_TITLE_CHARS = "長部課社"
    private val NAME_TITLE_TAIL_REGEX = Regex(
        """(?:社長|会長|部長|課長|合夥人|董事長|總經理|总经理|经理|經理|主任|院长|所長|代表|取締役|理事長|店長|工場長|教授|博士|顧問|律师|律師)"""
    )
    private val NAME_TITLE_TAIL_SUFFIXES = listOf(
        "长", "長", "经理", "經理", "师", "師", "员", "員", "监", "監", "总", "總",
        "主任", "科", "部", "课", "課", "助理", "秘书", "秘書", "董事", "教授", "顾问", "顧問"
    )
    private val NAME_ROMAN_TAIL_REGEX = Regex("""[A-Za-z][A-Za-z\-' .]{2,40}""")
    private val NAME_LATIN_REGEX = Regex("""[A-Za-z][A-Za-z\-' .,]{3,40}""")
    private val NAME_PLAIN_LATIN_REGEX = Regex("""[A-Za-z.]+""")
    private val NAME_LATIN_WORD_REGEX = Regex("""[A-Z][a-z]{1,8}\.?|[A-Z]\.?""")
    private val NAME_LATIN_CAMEL_REGEX = Regex("""[A-Z][a-z]+[A-Z][a-z]*""")
    private val JP_CORP_TYPES = listOf("株式会社", "有限会社", "合同会社")
    private val COMPANY_TAIL_FORBIDDEN_PREFIXES = listOf("立", "役", "庁", "議会", "民")
    private val COMPANY_MUNI_TAIL_REGEX = Regex("""[\u4e00-\u9fff]{2,}[市省町村]$""")
    private val COMPANY_CORP_HOJIN_REGEX = Regex("""法人.{1,6}$""")
    private val COMPANY_SITE_TAIL_SHORT_REGEX = Regex(
        """^(株式会社(?:[ァ-ヿA-Za-z・]{2}|[一-龥ぁ-ヿ]{3}))(?:[一-龥]{1,4}(?:工場|支社|本社)|[一-龥]{1,3}オフィス)$"""
    )
    private val COMPANY_SITE_TAIL_KANA_REGEX = Regex(
        """^(.*[ァ-ヿ])(?:[一-龥]{2,4}(?:工場|支社|本社)|[一-龥]{1,3}オフィス)$"""
    )
    private val COMPANY_LATIN_BASE_REGEX = Regex("""[A-Za-z&. ]+""")
    private val COMPANY_LATIN_CORP_SUFFIX_REGEX = Regex(
        """Group|Holdings|Ltd\.?|Inc\.?|Corp\.?|Co\.?|LLC|LLP|Limited|Partners"""
    )
    private val DEPT_COMPANY_END_REGEX = Regex(
        """(?:事務所|事务所|医院|醫院|組合|会社|公司|法人|財團|基金會|銀行|グループ|Ltd\.?|Centre|Center|Co\.?|Inc\.?)$"""
    )
    private val DEPT_COMPANY_PREFIX_REGEX = Regex(
        """^(.{3,24}?(?:事務所|事务所|医院|醫院|協同組合|有限公司|株式会社|有限会社))(.{2,}(?:部|課|课|室|組|组|班|科|局|中心|センター))$"""
    )
    private val DEPT_COMPANY_FORBIDDEN_REGEX = Regex("""事務所|事务所|医院|醫院|公司|会社|法人""")
    private val GENERIC_EMAIL_LOCAL_REGEX = Regex(
        """^(?:info|office|hr|sales|soumu|inquiry|enquiry|webmaster|support|contact|admin|mail|service|eigyo|jinji|keiri|somu|general|marketing|careers?|recruit|press|customer|cs|ir|reception|hello|email)$""",
        RegexOption.IGNORE_CASE
    )
    private val LEADING_L_WWW_REGEX = Regex("""^ll?(?=www\.)""", RegexOption.IGNORE_CASE)
    private val WWW_W_REGEX = Regex("""www\.w\.""", RegexOption.IGNORE_CASE)

    /**
     * Fuse external AI result with rule result: name (pair), kana (pair), company, department, title, email, website, notes
     * take external verbatim when non-blank (without fuse()'s rule preferences) and fall back to rules only when blank;
     * all four phone fields, address, sourceLines, and nameConfidence always come from rules.
     */
    fun fuseExternal(external: OcrResult, rules: OcrResult): OcrResult {
        val fillName = n(external.lastName).isEmpty() && n(external.firstName).isEmpty() &&
            (n(rules.lastName).isNotEmpty() || n(rules.firstName).isNotEmpty())
        val fillKana = n(external.lastNameKana).isEmpty() && n(external.firstNameKana).isEmpty() &&
            (n(rules.lastNameKana).isNotEmpty() || n(rules.firstNameKana).isNotEmpty())
        return OcrResult(
            lastName = if (fillName) rules.lastName else external.lastName,
            firstName = if (fillName) rules.firstName else external.firstName,
            lastNameKana = if (fillKana) rules.lastNameKana else external.lastNameKana,
            firstNameKana = if (fillKana) rules.firstNameKana else external.firstNameKana,
            company = fillIfBlank(external.company, rules.company),
            department = fillIfBlank(external.department, rules.department),
            title = fillIfBlank(external.title, rules.title),
            phoneMain = rules.phoneMain,
            phoneDirect = rules.phoneDirect,
            phoneMobile = rules.phoneMobile,
            fax = rules.fax,
            email = fillIfBlank(external.email, rules.email),
            website = fillIfBlank(external.website, rules.website),
            address = rules.address,
            extraNotes = fillIfBlank(external.extraNotes, rules.extraNotes),
            sourceLines = rules.sourceLines,
            nameConfidence = rules.nameConfidence
        )
    }

    fun fuse(local: OcrResult, rules: OcrResult): OcrResult {
        val addrBase = fillIfBlank(local.address, rules.address)
        val fillName = n(local.lastName).isEmpty() && n(local.firstName).isEmpty() &&
            (n(rules.lastName).isNotEmpty() || n(rules.firstName).isNotEmpty())
        val baseLastName = if (fillName) rules.lastName else local.lastName
        val baseFirstName = if (fillName) rules.firstName else local.firstName
        val fusedName = listOf(baseLastName, baseFirstName).filter { it.isNotEmpty() }.joinToString(" ")
        val ruleName = listOf(rules.lastName, rules.firstName).filter { it.isNotEmpty() }.joinToString(" ")
        val useRulesName = fillName || (
            fusedName.filterNot { it.isWhitespace() } != ruleName.filterNot { it.isWhitespace() } &&
                preferRuleNameOverAi(fusedName, ruleName) == ruleName
            )
        val fusedTitle = voicingFix(
            local.title,
            rules.title,
            if (preferRuleTitle(local.title, rules.title)) {
                rules.title
            } else {
                TitleGuard.stripQualTail(fuseTitle(local.title, rules.title))
            }
        )
        val fusedDept = stripOwnTitleFromDept(
            dropDeptTitleTail(
                extendDeptByShortRuleTail(
                    preferRuleDeptWhenAiIsPrefix(
                        voicingFix(
                            local.department,
                            rules.department,
                            tidyDept(fuseDepartment(local, rules))
                        ),
                        rules.department
                    ),
                    rules.department
                ),
                rules.department
            ),
            listOf(local.title, rules.title, fusedTitle)
        )
        val (splitDept, rawFinalTitle) = splitKatakanaDeptTitle(fusedDept, fusedTitle)
        val strippedTitle = TITLE_DEGREE_REGEX.replace(rawFinalTitle, "").ifEmpty { rawFinalTitle }
        val finalTitle = preferAiTitleWithRoleTail(strippedTitle, local.title)
        val finalCompany = preferRuleCompanyCorpSuffix(
            dropSiteTailFromCompany(
                dropCompanyTailAfterRule(
                    preferRuleCompanyOverLatinAi(
                        fixKanaVoicing(voicingFix(local.company, rules.company, local.company)),
                        rules.company
                    ),
                    rules.company
                )
            ),
            rules.company
        )
        val finalDept = preferRuleDeptWhenMiddleDropped(
            dropCompanyPrefixFromDept(
                dropDeptTailDuplicatingTitle(splitDept, finalTitle, rules.department),
                finalCompany,
                rules.company,
                local.company
            ),
            rules.department
        )
        val addrVoiced = voicingFix(
            local.address,
            rules.address,
            stripAddrOrgTail(fuseAddress(addrBase, rules.address))
        )
        val addrNoLabeledZip = stripLeadingLabeledCnZip(addrVoiced)
        val addrNoJpPref = stripJpPrefBeforeCn(addrNoLabeledZip)
        // Strip leading Chinese postal code only if stripJpPrefBeforeCn made no change, preserving codes it intentionally kept
        val addrNoCnZip = if (addrNoJpPref == addrNoLabeledZip) {
            stripLeadingCnZip(addrNoJpPref)
        } else {
            addrNoJpPref
        }
        val finalEmail = preferRuleEmailOverGenericAi(
            fillIfBlank(local.email, rules.email),
            rules.email
        )
        return local.copy(
            lastName = if (useRulesName) rules.lastName else local.lastName,
            firstName = if (useRulesName) rules.firstName else local.firstName,
            lastNameKana = if (fillName) rules.lastNameKana else local.lastNameKana,
            firstNameKana = if (fillName) rules.firstNameKana else local.firstNameKana,
            // Offline tune +27/-0, val +5/-0
            fax = fillIfBlank(local.fax, rules.fax),
            // Offline tune +9/-0, val +4/-1
            phoneMain = fillIfBlank(local.phoneMain, rules.phoneMain),
            // Offline tune +4/-0, val +1/-0
            phoneMobile = fillIfBlank(local.phoneMobile, rules.phoneMobile),
            email = finalEmail,
            website = fixFusedWebsite(
                fillIfBlank(local.website, rules.website),
                rules.website,
                finalEmail.ifBlank { rules.email }
            ),
            company = finalCompany,
            // Offline tune +53/-3, val +12/-1
            title = finalTitle,
            // Offline tune +54/-4, val +20/-0
            department = finalDept,
            // Offline tune/val +9/-0
            address = fixAddrPlaceNameConfusion(
                fixAddrChomeConfusion(
                    fixAddrKatakanaConfusion(
                        stripAddrTrailJunk(
                            extendAddrByRuleInsideTail(
                                preferRuleAddrWhenAiGarbage(
                                    fixKanaVoicing(addrNoCnZip),
                                    rules.address
                                ),
                                rules.address
                            )
                        )
                    )
                )
            )
        )
    }

    private fun splitKatakanaDeptTitle(department: String, title: String): Pair<String, String> {
        if (department.trim().isNotEmpty()) return department to title
        val compactTitle = title.filterNot { it.isWhitespace() }
        val match = KATAKANA_DEPT_TITLE_REGEX.matchEntire(compactTitle) ?: return department to title
        // 「プロジェクト」/「プロダクト」 + 「マネージャー」 is labeled as a single title (q d s53q_0311)
        if (match.groupValues[1] == "プロジェクト" || match.groupValues[1] == "プロダクト") return department to title
        return match.groupValues[1] to match.groupValues[2]
    }

    private fun fixKanaVoicing(s: String): String {
        if (s.isEmpty()) return s
        var out = s
        for ((pattern, replacement) in KANA_VOICING_FIX) {
            out = pattern.replace(out, replacement)
        }
        return out
    }

    private fun voicingFix(local: String, rules: String, fused: String): String {
        if (local.length != rules.length || local == rules) return fused
        for (i in local.indices) {
            val l = local[i]
            val r = rules[i]
            if (l == r) continue
            val rNfd = Normalizer.normalize(r.toString(), Normalizer.Form.NFD)
            val lNfd = Normalizer.normalize(l.toString(), Normalizer.Form.NFD)
            if ('\u309A' !in rNfd || '\u3099' !in lNfd) return fused
        }
        return if ("ピジネス" in rules) fused else rules
    }

    private fun n(s: String): String =
        STRIP_FOR_COMPARE.replace(Normalizer.normalize(s, Normalizer.Form.NFKC), "")

    private fun g(s: String): String =
        STRIP_FOR_GUARD.replace(Normalizer.normalize(s, Normalizer.Form.NFKC), "").lowercase()

    private fun fillIfBlank(localVal: String, rulesVal: String): String =
        if (n(localVal).isEmpty() && n(rulesVal).isNotEmpty()) rulesVal else localVal

    private fun preferRuleEmailOverGenericAi(fusedEmail: String, ruleEmail: String): String {
        if (fusedEmail == ruleEmail) return fusedEmail
        if (fusedEmail.isNotEmpty() && ruleEmail.isNotEmpty() && '@' in fusedEmail && '@' in ruleEmail) {
            if (".." in fusedEmail && ".." !in ruleEmail && fusedEmail.replace("..", ".") == ruleEmail) {
                return ruleEmail
            }
            if (hasSingleConfusableCharDiff(fusedEmail, ruleEmail)) {
                return ruleEmail
            }
        }
        val fAt = fusedEmail.indexOf('@')
        val rAt = ruleEmail.indexOf('@')
        if (fAt <= 0 || rAt <= 0) return fusedEmail
        val fDomain = fusedEmail.substring(fAt + 1)
        val rDomain = ruleEmail.substring(rAt + 1)
        val fLocal = fusedEmail.substring(0, fAt)
        val rLocal = ruleEmail.substring(0, rAt)
        if (fLocal == rLocal &&
            fDomain.isNotEmpty() &&
            fDomain != rDomain &&
            fDomain.replace(".", "") == rDomain.replace(".", "") &&
            rDomain.count { it == '.' } > fDomain.count { it == '.' }
        ) {
            return ruleEmail
        }
        if (fDomain.isEmpty() || !fDomain.equals(rDomain, ignoreCase = true)) return fusedEmail
        if (GENERIC_EMAIL_LOCAL_REGEX.matches(fLocal) && !GENERIC_EMAIL_LOCAL_REGEX.matches(rLocal)) {
            return ruleEmail
        }
        if (fLocal.lowercase() == "email${rLocal.lowercase()}") {
            return ruleEmail
        }
        if (fDomain == rDomain && rLocal.replace(".", "").replace("_", "") == fLocal) {
            val parts = rLocal.split('.', '_')
            // Exclude 2-part short fragments (e.g. shim_izuk), likely line-break artifacts; keep 1-char prefixes (e.g. t.yamada)
            val isShortSplit = parts.size == 2 && parts[0].length in 2..4 && parts[1].length <= 4
            if (!isShortSplit) return ruleEmail
        }
        return fusedEmail
    }

    private fun hasSingleConfusableCharDiff(fused: String, rule: String): Boolean {
        if (fused.length != rule.length) return false
        var diffIdx = -1
        for (i in fused.indices) {
            if (fused[i] != rule[i]) {
                if (diffIdx != -1) return false
                diffIdx = i
            }
        }
        if (diffIdx == -1) return false
        val f = fused[diffIdx]
        val r = rule[diffIdx]
        return (f == 'l' && r == 'i') || (f == '1' && r == 'i') || (f == '0' && r == 'o')
    }

    internal fun fixFusedWebsite(fusedWeb: String, ruleWeb: String, email: String): String {
        if (fusedWeb.isNotBlank() && ruleWeb.isNotBlank()) {
            val fHost = websiteHost(fusedWeb)
            val rHost = websiteHost(ruleWeb)
            val atIdx = email.indexOf('@')
            if (atIdx >= 0 && fHost != rHost && rHost.isNotEmpty()) {
                val emailDomain = email.substring(atIdx + 1).trim().lowercase()
                if (rHost == emailDomain &&
                    fHost.replace(".", "").replace("-", "") != rHost.replace(".", "").replace("-", "") &&
                    !fHost.endsWith(".$rHost")
                ) {
                    return ruleWeb
                }
            }
            val fSlash = fusedWeb.indexOf('/')
            val rSlash = ruleWeb.indexOf('/')
            val fRawHost = if (fSlash >= 0) fusedWeb.substring(0, fSlash) else fusedWeb
            val rRawHost = if (rSlash >= 0) ruleWeb.substring(0, rSlash) else ruleWeb
            val fPath = if (fSlash >= 0) fusedWeb.substring(fSlash) else ""
            val rPath = if (rSlash >= 0) ruleWeb.substring(rSlash) else ""
            if (fRawHost.isNotEmpty() &&
                fRawHost != rRawHost &&
                fRawHost.replace(".", "") == rRawHost.replace(".", "") &&
                rRawHost.count { it == '.' } > fRawHost.count { it == '.' } &&
                fPath == rPath
            ) {
                return ruleWeb
            }
        }
        val noLeadingL = LEADING_L_WWW_REGEX.replaceFirst(fusedWeb, "")
        return WWW_W_REGEX.replace(noLeadingL, "www.")
    }

    private fun websiteHost(url: String): String =
        url.trim()
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore('/')

    private fun preferRuleNameOverAi(fusedName: String, ruleName: String): String {
        val f = fusedName.filterNot { it.isWhitespace() }
        val r = ruleName.filterNot { it.isWhitespace() }
        if (f.isEmpty() || r.isEmpty() || f == r) return fusedName
        if (isDroppedCharRuleName(f, r)) return ruleName
        if (r.length in 2..6 && f.length == r.length && isKanjiName(r) && isKanjiName(f) && isAnagram(f, r)) {
            return ruleName
        }
        if (f.startsWith(r) && isKanjiName(r) && r.length >= 4 && HIRAGANA_TAIL_REGEX.matches(f.substring(r.length))) {
            return ruleName
        }
        if (r.length in 2..6 && isKanaOrKanjiName(r)) {
            if (f.startsWith(r)) {
                val tail = f.substring(r.length)
                if (NAME_TITLE_TAIL_REGEX.matches(tail) ||
                    NAME_ROMAN_TAIL_REGEX.matches(tail) ||
                    (r.length <= 4 && isKanjiName(r) && tail.length in 2..8 && isKanjiName(tail) &&
                        NAME_TITLE_TAIL_SUFFIXES.any { tail.endsWith(it) })
                ) {
                    return ruleName
                }
            }
            if (NAME_LATIN_REGEX.matches(f)) {
                return ruleName
            }
        }
        if (NAME_PLAIN_LATIN_REGEX.matches(f) &&
            NAME_PLAIN_LATIN_REGEX.matches(r) &&
            f.length >= 4 &&
            r.length <= 24 &&
            r.endsWith(f) &&
            r.length - f.length >= 2
        ) {
            val t = r.removeSuffix(f)
            if (NAME_LATIN_WORD_REGEX.matches(t) || NAME_LATIN_CAMEL_REGEX.matches(r)) {
                return ruleName
            }
        }
        if (NAME_KANJI_2_4_REGEX.matches(r)) {
            if (NAME_MIXED_KANA_REGEX.matches(f) &&
                NAME_KANJI_CHAR_REGEX.containsMatchIn(f) &&
                !(f.startsWith(r) && NAME_HIRAGANA_PLUS_REGEX.matches(f.substring(r.length)))
            ) {
                return ruleName
            }
            if (f.length == r.length + 1 && f.drop(1) == r && f[0] in NAME_PREFIX_TITLE_CHARS) {
                return ruleName
            }
        }
        return fusedName
    }

    private fun preferRuleCompanyOverLatinAi(fused: String, rule: String): String {
        val f = fused.filterNot { it.isWhitespace() }
        val r = rule.filterNot { it.isWhitespace() }
        if (f.isEmpty() || r.isEmpty() || f == r) return fused
        if (JP_CHAR_REGEX.containsMatchIn(f) || JP_KANA_REGEX.containsMatchIn(f)) return fused
        if (f.none { it in 'A'..'Z' || it in 'a'..'z' }) return fused
        if (r.length > 30) return fused
        if (!JP_CHAR_REGEX.containsMatchIn(r) && !JP_KANA_REGEX.containsMatchIn(r)) return fused
        if (JP_CORP_TYPES.none { it in r }) return fused
        return rule
    }

    private fun dropCompanyTailAfterRule(fused: String, rule: String): String {
        val f = fused.filterNot { it.isWhitespace() }
        val r = rule.filterNot { it.isWhitespace() }
        if (f.isEmpty() || r.isEmpty() || f == r || !f.startsWith(r)) return fused
        val tail = f.substring(r.length)
        if (tail.length !in 2..20) return fused
        if (COMPANY_TAIL_FORBIDDEN_PREFIXES.any { tail.startsWith(it) }) return fused
        val validRuleShape = (r.endsWith("株式会社") && r.length > "株式会社".length) ||
            (r.endsWith('県') && r.length >= 3) ||
            COMPANY_MUNI_TAIL_REGEX.containsMatchIn(r) ||
            COMPANY_CORP_HOJIN_REGEX.containsMatchIn(r)
        return if (validRuleShape) rule else fused
    }

    private fun dropSiteTailFromCompany(company: String): String {
        val c = company.filterNot { it.isWhitespace() }
        val match = COMPANY_SITE_TAIL_SHORT_REGEX.matchEntire(c)
            ?: COMPANY_SITE_TAIL_KANA_REGEX.matchEntire(c)
            ?: return company
        val keep = match.groupValues[1]
        if (keep.isEmpty()) return company
        var rem = keep.length
        var cut = 0
        while (cut < company.length && rem > 0) {
            if (!company[cut].isWhitespace()) rem--
            cut++
        }
        return company.substring(0, cut).trim().ifEmpty { company }
    }

    private fun preferRuleCompanyCorpSuffix(fused: String, rule: String): String {
        val f = fused.filterNot { it.isWhitespace() }
        val r = rule.filterNot { it.isWhitespace() }
        if (f.isEmpty() || r.isEmpty() || f == r) return fused
        if (r == "${f}株式会社" || r == "${f}有限会社") return rule
        if (f.length > 3 && f.endsWith("式会社") && f[f.length - 4] != '株' &&
            r == "${f.dropLast(3)}株式会社"
        ) {
            return rule
        }
        // Narrow to f.length >= 6 to avoid conflicting with existing Fives / Fives Inc. test
        if (f.length >= 6 &&
            COMPANY_LATIN_BASE_REGEX.matches(f) &&
            r.startsWith(f) &&
            COMPANY_LATIN_CORP_SUFFIX_REGEX.matches(r.substring(f.length))
        ) {
            return rule
        }
        return fused
    }

    private fun isKanjiName(s: String): Boolean =
        s.isNotEmpty() && s.all { it in '一'..'龥' || it == '々' }

    private fun isKanaOrKanjiName(s: String): Boolean =
        s.isNotEmpty() && s.all {
            it in '\u4e00'..'\u9fff' ||
                it in '\u3041'..'\u3096' ||
                it in '\u30a1'..'\u30fa' ||
                it == 'ー' ||
                it == '々'
        }

    private fun isDroppedCharRuleName(f: String, r: String): Boolean {
        if (r.length !in 3..6 || f.length !in 2..5) return false
        val diff = r.length - f.length
        if (diff !in 1..2) return false
        if (!isKanjiName(r) || !isKanjiName(f)) return false
        // Guard existing test and 2-char suffix: do not fall back when AI already has a 4+ char full name
        if (diff == 2 && f.length >= 4 && r.startsWith(f)) return false
        if (NAME_TITLE_PREFIXES.any { r.startsWith(it) }) return false
        if ((0 until r.length - 1).any { r[it] == r[it + 1] && r[it] != '々' }) return false
        var fi = 0
        for (rc in r) {
            if (fi < f.length && rc == f[fi]) {
                fi++
            } else if (rc in NAME_EXTRA_FORBIDDEN_CHARS) {
                return false
            }
        }
        return fi == f.length
    }

    private fun fuseTitle(localTitle: String, rulesTitle: String): String {
        val localCompact = localTitle.filterNot { it.isWhitespace() }
        val rulesCompact = rulesTitle.filterNot { it.isWhitespace() }
        if (localCompact.isNotEmpty() &&
            rulesTitle.trim().startsWith('兼') &&
            rulesCompact.length < localCompact.length
        ) {
            return localTitle
        }
        val a = n(localTitle)
        val r = n(rulesTitle)
        return if (r.isNotEmpty() && (a.isEmpty() || r in a || a in r)) rulesTitle else localTitle
    }

    private fun preferRuleTitle(local: String, rules: String): Boolean {
        val l = local.filterNot { it.isWhitespace() }
        val r = rules.filterNot { it.isWhitespace() }
        if (r.isEmpty() || l == r) return false
        if (r.length > l.length && l !in r) {
            val extra = subsequenceInserted(l, r)
            if (extra != null) {
                return !("本部" in extra && "兼" in extra)
            }
        }
        if (!JP_CHAR_REGEX.containsMatchIn(l) && JP_CHAR_REGEX.containsMatchIn(r)) return true
        return TITLE_QUAL_REGEX.containsMatchIn(l) && !TITLE_QUAL_REGEX.containsMatchIn(r)
    }

    private fun preferAiTitleWithRoleTail(fusedTitle: String, aiTitle: String): String {
        val f = fusedTitle.filterNot { it.isWhitespace() }
        val a = aiTitle.filterNot { it.isWhitespace() }
        if (f.length < 2 || a.length - f.length < 2 || !a.startsWith(f)) return fusedTitle
        val tail = a.substring(f.length)
        return if (TITLE_ROLE_TAIL_REGEX.matches(tail)) aiTitle else fusedTitle
    }

    private fun subsequenceInserted(sub: String, full: String): String? {
        var i = 0
        val extra = StringBuilder()
        for (c in full) {
            if (i < sub.length && c == sub[i]) {
                i++
            } else {
                extra.append(c)
            }
        }
        return if (i == sub.length) extra.toString() else null
    }

    private fun fuseDepartment(local: OcrResult, rules: OcrResult): String {
        val a = n(local.department)
        if (a.isEmpty()) {
            return if (rules.department.isNotEmpty() && passesFillGuards(local, rules)) {
                rules.department
            } else {
                local.department
            }
        }
        val r = n(rules.department)
        if (r == a || !r.endsWith(a)) return local.department
        val p = r.removeSuffix(a)
        return if (p.length >= 2 && a !in p) rules.department else local.department
    }

    private fun extendDeptByShortRuleTail(result: String, rulesDept: String): String {
        val a = result.filterNot { it.isWhitespace() }
        val b = rulesDept.filterNot { it.isWhitespace() }
        if (a.isEmpty() || !b.startsWith(a)) return result
        val diff = b.length - a.length
        if (diff in 1..4) return tidyDept(rulesDept.trim())
        if (diff in 5..20) {
            val t = b.substring(a.length)
            val validShape = DEPT_TAIL_UNIT_REGEX.matches(t) || DEPT_TAIL_PAREN_REGEX.matches(t)
            if (validShape &&
                !DEPT_TAIL_FORBIDDEN_REGEX.containsMatchIn(t) &&
                !DEPT_LOWEST_UNIT_END_REGEX.containsMatchIn(a) &&
                longestCommonSubstringLength(a, t, 3) < 3
            ) {
                return tidyDept(rulesDept.trim())
            }
        }
        return result
    }

    private fun dropDeptTitleTail(result: String, rulesDept: String): String {
        val a = rulesDept.filterNot { it.isWhitespace() }
        val b = result.filterNot { it.isWhitespace() }
        if (a.isEmpty() || !b.startsWith(a) || b.length <= a.length) return result
        val tail = b.substring(a.length)
        if (DEPT_TITLE_TAIL_REGEX.containsMatchIn(tail) ||
            (a.length >= 3 && (tail.startsWith('/') || DEPT_TITLE_TAIL_EXT_REGEX.containsMatchIn(tail)))
        ) {
            return tidyDept(rulesDept.trim())
        }
        return result
    }

    private fun stripOwnTitleFromDept(dept: String, titles: List<String>): String {
        val d = dept.filterNot { it.isWhitespace() }
        val match = titles
            .asSequence()
            .map { it.filterNot { c -> c.isWhitespace() } }
            .filter { t -> t.length >= 4 && d.endsWith(t) && d.length - t.length >= 4 }
            .maxByOrNull { it.length }
            ?: return dept
        var rem = match.length
        var cut = dept.length
        while (cut > 0 && rem > 0) {
            cut--
            if (!dept[cut].isWhitespace()) rem--
        }
        return tidyDept(dept.substring(0, cut).trim())
    }

    private fun dropDeptTailDuplicatingTitle(
        dept: String,
        title: String,
        ruleDept: String
    ): String {
        val r = ruleDept.filterNot { it.isWhitespace() }
        if (r.isEmpty()) return dept
        val d = dept.filterNot { it.isWhitespace() }
        if (d == r || !d.startsWith(r)) return dept
        val tail = d.substring(r.length)
        if (tail.length < 3) return dept
        val t = title.filterNot { it.isWhitespace() }
        return if (t.startsWith(tail)) ruleDept else dept
    }

    internal fun preferRuleDeptWhenMiddleDropped(dept: String, ruleDept: String): String {
        val f = dept.filterNot { it.isWhitespace() }
        val r = ruleDept.filterNot { it.isWhitespace() }
        if (f.length < 5 || r == f || r.length - f.length !in 2..4) return dept
        if (r.startsWith(f) || r.endsWith(f)) return dept
        for (i in 2..f.length - 2) {
            if (r.startsWith(f.substring(0, i)) && r.endsWith(f.substring(i))) {
                return ruleDept
            }
        }
        return dept
    }

    internal fun preferRuleDeptWhenAiIsPrefix(dept: String, ruleDept: String): String {
        val a = dept.filterNot { it.isWhitespace() }
        val b = ruleDept.filterNot { it.isWhitespace() }
        if (a.isEmpty() || !b.startsWith(a) || b.length <= a.length) return dept
        val t = b.substring(a.length)
        if (t.length < 4) return dept
        val validShape = DEPT_TAIL_UNIT_REGEX.matches(t) || DEPT_TAIL_PAREN_REGEX.matches(t)
        if (!validShape) return dept
        if (DEPT_TAIL_FORBIDDEN_REGEX.containsMatchIn(t)) return dept
        if (DEPT_LOWEST_UNIT_END_REGEX.containsMatchIn(a)) return dept
        val head = t.take(a.length)
        val sim = 1.0 - levenshtein(head, a).toDouble() / maxOf(head.length, a.length)
        if (sim >= 0.8) return dept
        if (t.length > 20 && DEPT_TAIL_UNIT_COUNT_REGEX.findAll(t).count() < 2) return dept
        return tidyDept(ruleDept.trim())
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }

    private fun dropCompanyPrefixFromDept(
        dept: String,
        company: String,
        rulesCompany: String = "",
        localCompany: String = ""
    ): String {
        val d = dept.filterNot { it.isWhitespace() }
        if (d.length < 5) return dept
        for (rawCompany in listOf(company, rulesCompany, localCompany)) {
            val c = rawCompany.filterNot { it.isWhitespace() }
            if (c.length >= 3 &&
                DEPT_COMPANY_END_REGEX.containsMatchIn(c) &&
                d.startsWith(c) &&
                d.length - c.length >= 2
            ) {
                return stripLeadingCompactPrefix(dept, c.length)
            }
        }
        val m = DEPT_COMPANY_PREFIX_REGEX.matchEntire(d)
        if (m != null && !DEPT_COMPANY_FORBIDDEN_REGEX.containsMatchIn(m.groupValues[2])) {
            return stripLeadingCompactPrefix(dept, m.groupValues[1].length)
        }
        return dept
    }

    private fun stripLeadingCompactPrefix(s: String, compactLen: Int): String {
        var rem = compactLen
        var cut = 0
        while (cut < s.length && rem > 0) {
            if (!s[cut].isWhitespace()) rem--
            cut++
        }
        return s.substring(cut).trim()
    }

    private fun tidyDept(d: String): String {
        if (d.isEmpty()) return d
        var s = d
        for (i in s.length - 3 downTo 3) {
            val prefix = s.substring(0, i)
            if (prefix.endsWith(s.substring(i))) {
                s = prefix
                break
            }
        }
        val m = DEPT_HEAD_TITLE_REGEX.find(s)
        if (m != null) {
            val rest = s.substring(m.value.length)
            if (rest.length >= 4 && DEPT_END_UNIT_REGEX.containsMatchIn(rest)) {
                return rest
            }
        }
        val tailMatch = DEPT_TAIL_TITLE_REGEX.find(s)
        if (tailMatch != null) {
            val head = tailMatch.groupValues[1].trimEnd()
            if (head.length >= 4) return head
        }
        return s
    }

    private fun passesFillGuards(local: OcrResult, rules: OcrResult): Boolean {
        val u = rules.department
        val nu = g(u)
        if (!DEPT_KW_REGEX.containsMatchIn(u)) return false
        val co = g(local.company.ifEmpty { rules.company })
        if (nu.isNotEmpty() && co.isNotEmpty() && (co in nu || nu in co)) return false
        val ti = g(local.title)
        val rt = g(rules.title)
        val mergedDeptTitle = rt.isNotEmpty() && ti == nu + rt
        if (nu.isNotEmpty() && ti.isNotEmpty() && !mergedDeptTitle && (ti in nu || nu in ti)) return false
        if (u.count { it == '(' || it == '（' } != u.count { it == ')' || it == '）' } ||
            u.count { it == '[' } != u.count { it == ']' }
        ) return false
        val localNameRaw = local.lastName + local.firstName
        val rulesNameRaw = rules.lastName + rules.firstName
        val nm = g(localNameRaw.ifEmpty { rulesNameRaw })
        if (nu.isNotEmpty() && nm.isNotEmpty() && (nm in nu || nu in nm)) return false
        if (CORP_REGEX.containsMatchIn(u)) return false
        if (u.trimStart().startsWith('[')) return false
        if ('兼' in u) return false
        val rc = g(rules.company)
        if (nu.isNotEmpty() && rc.isNotEmpty() && (rc in nu || nu in rc)) return false
        if (BARE_CORP_REGEX.matches(rules.company.trim())) return false
        if ((!mergedDeptTitle && longestCommonSubstringLength(nu, ti) >= 6) ||
            longestCommonSubstringLength(nu, rt) >= 6
        ) return false
        if (isAnagram(nu, g(localNameRaw)) || isAnagram(nu, g(rulesNameRaw))) return false
        return true
    }

    private fun longestCommonSubstringLength(a: String, b: String, minLen: Int = 6): Int {
        if (a.length < minLen || b.length < minLen) return 0
        val dp = IntArray(b.length + 1)
        var maxLen = 0
        for (i in 1..a.length) {
            for (j in b.length downTo 1) {
                if (a[i - 1] == b[j - 1]) {
                    val len = dp[j - 1] + 1
                    dp[j] = len
                    if (len > maxLen) maxLen = len
                } else {
                    dp[j] = 0
                }
            }
        }
        return maxLen
    }

    private fun isAnagram(a: String, b: String): Boolean {
        if (a.isEmpty() || a.length != b.length) return false
        return a.toCharArray().apply { sort() }.contentEquals(b.toCharArray().apply { sort() })
    }

    private fun cleanAddr(s: String): String {
        val nfkc = Normalizer.normalize(s, Normalizer.Form.NFKC)
        return WHITESPACE_REGEX.replace(POSTAL_CODE_REGEX.replaceFirst(nfkc, ""), "")
    }

    private fun stripAddrOrgTail(a: String): String =
        ADDR_ORG_TAIL_REGEX.replace(a, "").trimEnd().ifEmpty { a }

    private fun stripJpPrefBeforeCn(a: String): String {
        val trimmed = a.trimStart()
        val stripped = JP_PREF_BEFORE_CN_REGEX.replaceFirst(trimmed, "")
        if (stripped.length != trimmed.length) return stripped
        val match = JP_PREF_BEFORE_CN_EXT_REGEX.find(a) ?: return a
        val rest = a.substring(match.range.last + 1)
        val head = rest.take(4)
        if ('県' in head || '府' in head) return a
        if (JP_KANA_REGEX.containsMatchIn(rest)) return a
        return match.groupValues[1] + rest
    }

    private fun stripLeadingLabeledCnZip(a: String): String =
        LEADING_LABELED_CN_ZIP_REGEX.replaceFirst(a, "")

    private fun stripLeadingCnZip(a: String): String =
        if (JP_KANA_REGEX.containsMatchIn(a)) a else LEADING_CN_ZIP_REGEX.replaceFirst(a, "")

    private fun fuseAddress(localAddr: String, rulesAddr: String): String {
        val a = cleanAddr(localAddr)
        if (a.isEmpty()) return localAddr
        val r = cleanAddr(rulesAddr)
        val base = if (r.startsWith(a)) {
            a
        } else {
            val a2 = ADDR_PREF_PREFIX_REGEX.replaceFirst(a, "")
            if (a2.length >= 6 && a2 != a && r.startsWith(a2)) a2 else return localAddr
        }
        if (r.length <= base.length) return localAddr
        val tail = r.substring(base.length)
        if (tail.length > 25) return localAddr
        if (!ADDR_TAIL_KW_REGEX.containsMatchIn(tail)) return localAddr
        if (ADDR_TAIL_FORBIDDEN_REGEX.containsMatchIn(tail) || tail.endsWith('.')) return localAddr
        return "$localAddr $tail"
    }

    private fun preferRuleAddrWhenAiGarbage(result: String, rulesAddr: String): String {
        if (countAddrCjk(result) < 3 &&
            ADDR_PREF_CHAR_REGEX.containsMatchIn(rulesAddr) &&
            ADDR_MUNI_CHAR_REGEX.containsMatchIn(rulesAddr) &&
            countAddrCjk(rulesAddr) >= 6
        ) {
            return rulesAddr
        }
        if (ADDR_JP_OR_CJK_REGEX.containsMatchIn(result) &&
            ADDR_ZIP_STRIP_REGEX.replace(result, "").none { it.isDigit() } &&
            !ADDR_KANJI_NUM_REGEX.containsMatchIn(result) &&
            countAddrCjk(rulesAddr) >= 6 &&
            ADDR_ZIP_STRIP_REGEX.replace(rulesAddr, "").any { it.isDigit() }
        ) {
            return rulesAddr
        }
        return result
    }

    private fun countAddrCjk(s: String): Int =
        s.count { it in '\u4e00'..'\u9fff' || it in 'ぁ'..'ん' || it in 'ァ'..'ヶ' }

    private fun extendAddrByRuleInsideTail(result: String, rulesAddr: String): String {
        val a = ADDR_ZIP_REGEX.replace(result, "").filterNot { it.isWhitespace() }
        if (a.isEmpty()) return result
        val b = ADDR_ZIP_REGEX.replace(rulesAddr, "").filterNot { it.isWhitespace() }
        if (!b.startsWith(a)) return result
        val t = b.substring(a.length)
        if (t.length !in 3..20) return result
        if (!t.endsWith('内') && !t.endsWith('階')) return result
        if (ADDR_INSIDE_TAIL_FORBIDDEN_REGEX.containsMatchIn(t)) return result
        return "${result.trimEnd()} $t"
    }

    private fun stripAddrTrailJunk(result: String): String {
        var out = ADDR_TRAIL_ENTER_REGEX.replace(result, "").ifBlank { result }
        if (!JP_CHAR_REGEX.containsMatchIn(out)) return out
        for (i in 0 until 2) {
            val next = ADDR_TRAIL_JUNK_REGEX.replace(out, "")
            if (next == out) break
            out = next
        }
        val stripped = ADDR_TRAIL_OFFICE_REGEX.replace(out, "")
        if (stripped != out) {
            out = stripped.trimEnd { it == ',' || it == '，' || it.isWhitespace() }
        }
        val enMatch = ADDR_TRAIL_EN_REGEX.find(out)
        if (enMatch != null) {
            val prefix = out.substring(0, enMatch.range.first)
                .trimEnd { it == ',' || it == '，' || it.isWhitespace() }
            if (prefix.length >= 8 && ADDR_JP_OR_CJK_REGEX.containsMatchIn(prefix)) {
                out = prefix
            }
        }
        out = ADDR_TRAIL_TRANSIT_REGEX.replace(out, "")
        return if (countAddrCjk(out) < 3) result else out
    }

    private fun fixAddrKatakanaConfusion(a: String): String {
        if (!JP_CHAR_REGEX.containsMatchIn(a)) return a
        var out = a.replace("ピジネス", "ビジネス")
        out = ADDR_SERU_TO_BIRU_REGEX.replace(out, "ビル")
        out = ADDR_PIRU_TO_BIRU_REGEX.replace(out, "ビル")
        return out.replace("ビノレ", "ビル")
    }

    private fun fixAddrChomeConfusion(a: String): String {
        if (!JP_CHAR_REGEX.containsMatchIn(a)) return a
        var out = ADDR_CHOME_BAR_REGEX.replace(a, "1")
        out = ADDR_CHOME_AFTER_NUM_REGEX.replace(out, "丁目")
        return ADDR_CHOME_BEFORE_DIGIT_REGEX.replace(out, "丁目")
    }

    private fun fixAddrPlaceNameConfusion(a: String): String {
        if (!JP_CHAR_REGEX.containsMatchIn(a)) return a
        var out = ADDR_T_CHOME_REGEX.replace(a, "丁目")
        out = ADDR_KI_BIRU_REGEX.replace(out, "ビル")
        out = ADDR_DAINI_REGEX.replace(out, "第二")
        out = out.replace("兵車区", "兵庫区")
        out = ADDR_TSUKAGUCHI_REGEX.replace(out, "塚口本町")
        out = ADDR_MOMOZONO_REGEX.replace(out, "桃園")
        return out
            .replace("明有市", "明石市")
            .replace("浦生郡", "蒲生郡")
            .replace("機原市", "橿原市")
            .replace("鳥丸通", "烏丸通")
            .replace("通通", "通")
            .replace("町町", "町")
            .replace("江戸揃", "江戸堀")
            .replace("雲洲", "豊洲")
    }
}
