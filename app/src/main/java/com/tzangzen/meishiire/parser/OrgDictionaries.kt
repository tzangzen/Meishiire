package com.tzangzen.meishiire.parser

object OrgDictionaries {
    val LEGAL_ENTITY_KEYWORDS = listOf(
        "株式会社", "(株)", "㈱", "有限会社", "(有)", "㈲", "合同会社", "合資会社", "合名会社",
        "一般社団法人", "公益社団法人", "一般財団法人", "公益財団法人",
        "特定非営利活動法人", "NPO法人", "銀行", "信託銀行", "信用金庫", "信用組合", "農協", "学校法人", "医療法人", "社会福祉法人", "相互会社",
        "共同企業体", "独立行政法人", "国立研究開発法人", "国立大学法人", "地方独立行政法人", "弁護士法人", "税理士法人", "監査法人", "行政書士法人",
        "Co., Ltd.", "Co.,Ltd.", "Inc.", "Corp.", "Corporation", "LLC", "L.L.C.", "K.K.", "GmbH",
        "Pte. Ltd.", "Pte Ltd", "Pte", "Ltd.",
        "股份有限公司", "有限责任公司", "有限公司"
    )

    val GROUP_ENTITY_KEYWORDS = listOf(
        "グループ", "Group", "ホールディングス", "Holdings", "集团", "集團"
    )

    val DEPARTMENT_KEYWORDS = listOf(
        "事業本部", "営業本部", "管理本部", "開発本部", "技術本部", "生産本部", "統括本部", "本部",
        "事業部", "営業部", "開発部", "技術部", "総務部", "人事部", "経理部", "財務部", "法務部", "企画部", "広報部", "品質保証部", "製造部", "購買部", "調達部", "システム部", "情報システム部",
        "国際業務部", "技術開発部", "総務課", "機械工学科",
        "学部", "学科", "研究科", "研究所", "研究院", "研究室",
        "支社", "支店", "営業所", "事務所", "工場", "部付", "課付", "製作所", "カンパニー", "センター", "センタ", "ディビジョン", "グループ", "チーム", "ユニット",
        "事業所", "出張所", "事业群", "事業群", "委员会", "委員會",
        "本社", "本店", "支局", "医局", "専攻", "講座", "学系", "學系", "团队", "團隊", "分行", "支行", "车间", "車間",
        "部", "部門", "課", "课", "室", "局", "係", "班", "科", "处", "處", "事业部",
        "Division", "Department", "Dept.", "Dept", "Section", "Group", "Team", "Office", "Branch", "Unit", "Center", "Centre", "Laboratory", "Lab",
        "R&D", "Research & Development", "Global Sales", "Sales", "Marketing", "Engineering", "Operations", "Finance", "HR", "Legal", "IT", "Strategy", "Development", "Sustainability",
        "Human Resources", "Supply Chain", "Quality Assurance", "Customer Success", "Customer Support", "Customer Service",
        "Product Management", "Risk Management", "Internal Audit", "Public Relations", "Corporate Affairs", "Corporate Planning",
        "Information Technology", "General Affairs", "Regulatory Affairs", "Investor Relations",
        "Accounting", "Procurement", "Purchasing", "Compliance", "Treasury", "Administration"
    )

    val TITLE_KEYWORDS = listOf(
        // Degrees and licenses
        "博士(工学)", "博士(理学)", "博士(医学)", "博士(薬学)", "博士(農学)", "博士(学術)", "博士(経済学)", "博士(法学)", "博士(文学)",
        "博士", "修士", "学士", "Ph.D.", "Ph.D", "MBA",
        "技術士", "一級建築士", "二級建築士", "弁護士", "弁理士", "公認会計士", "税理士", "司法書士", "行政書士", "社会保険労務士", "中小企業診断士", "宅地建物取引士",

        // Chinese executives, partners, and management titles (Simplified/Traditional)
        "董事长兼总经理", "副董事长兼副总经理", "董事长", "副董事长", "执行董事", "非执行董事", "独立董事", "董事",
        "总经理", "副总经理", "常务副总经理", "总裁", "副总裁", "监事长", "监事", "秘书长", "干事长",
        "合伙人", "创始合伙人", "管理合伙人", "资深合伙人", "高级合伙人",
        "首席执行官", "首席技术官", "首席运营官", "首席财务官", "总监", "技术总监", "运营总监", "市场总监", "财务总监", "人事总监",
        "高级经理", "项目经理", "产品经理", "部门经理", "客户经理", "销售经理", "业务经理", "经理",
        "商务主管", "运营主管", "技术主管", "主管",
        "资深工程师", "高级工程师", "软件工程师", "硬件工程师", "系统架构师", "架构师", "工程师",
        "高级分析师", "分析师", "专员", "助理",

        // Japanese executives and management titles (incl. acting/assistant)
        "代表取締役会長", "代表取締役社長", "代表取締役副社長", "代表取締役専務", "代表取締役常務",
        "代表取締役", "取締役会長", "取締役社長", "取締役副社長", "取締役専務", "取締役常務", "社外取締役", "取締役",
        "代表執行役", "執行役員社長", "専務執行役員", "常務執行役员", "上席執行役員", "執行役員専務", "執行役員常務", "執行役員",
        "代表社員", "業務執行社員", "名誉会長", "最高顧問", "特別顧問", "名誉顧問", "常勤監査役", "社外監査役", "監査役",
        "会長", "副会長", "社長", "副社長", "専務", "常務", "相談役", "顧問", "参与", "参事", "副参事",
        "理事長", "副理事長", "理事", "監事", "評議員",
        "学長", "副学長", "学部長", "研究科長", "病院長", "院長", "副院長", "名誉教授", "特任教授", "客員教授", "准教授", "助教授", "教授", "講師", "助教", "助手",
        "研究員", "主任研究員", "上席研究員",
        "事業本部長", "副本部長", "本部長", "統括部長", "営業部長", "開発部長", "技術部長", "総務部長", "人事部長", "経理部長", "財務部長", "法務部長", "企画部長", "広報部長", "品質保証部長", "製造部長",
        "支社長", "副支社長", "支店長", "副支店長", "営業所長", "所長", "副所長", "工場長", "副工場長", "国際センター長", "センター長", "副センター長", "室長", "副室長", "局長", "副局長",
        "部長代理", "部長補佐", "副部長", "次長", "部長",
        "課長代理", "課長補佐", "課長",
        "係長代理", "係長", "班長",
        "グループ長", "グループリーダー", "チームリーダー", "プロジェクトリーダー", "プロジェクトマネージャー",
        "ゼネラルマネージャー", "ゼネラルマネジャー", "シニアマネージャー", "シニアマネジャー", "マネージャー", "マネジャー",
        "チーフエンジニア", "シニアエンジニア", "システムエンジニア", "エンジニア",
        "クリエイティブディレクター", "アートディレクター", "ディレクター", "プロデューサー", "コーディネーター",
        "シニアアドバイザー", "アドバイザー", "シニアフェロー", "フェロー", "シニアコンサルタント", "コンサルタント",
        "リーダー", "サブリーダー", "チーフ", "サブチーフ", "主幹", "主査", "副主査", "主任", "主事", "担当部長", "担当課長", "担当",
        "代表", "専任", "主席", "主席部員", "職長", "園長", "医師", "記者", "工事長", "副査", "運営委員", "委員", "股長", "主務", "基幹職",
        "技術総括", "チーム長", "グループ長代理", "室長代理", "支社長代理", "所長代理",
        "エキスパート", "アドミニストレーター", "マネージャ", "首席代表",

        // English titles
        "Executive Vice President", "Senior Vice President", "Vice President", "General Manager", "Deputy General Manager",
        "Managing Director", "Executive Director", "Senior Director", "Associate Director", "Art Director", "Technical Director", "Director",
        "Senior Manager, Global Sales", "Senior Manager", "Assistant Manager", "Project Manager", "Product Manager", "Account Manager", "Sales Manager", "Marketing Manager", "Engineering Manager", "IT Manager", "HR Manager", "R&D Manager", "Administration Manager", "Centre Manager", "Center Manager", "Laboratory Manager", "Lab Manager", "Branch Manager", "Manager",
        "Chief Executive Officer", "Chief Operating Officer", "Chief Financial Officer", "Chief Technology Officer", "Chief Information Officer", "Chief Marketing Officer", "Chief Scientific Officer",
        "President & CEO", "President and CEO", "Co-Founder", "Founder", "President", "Partner", "Senior Partner", "Managing Partner",
        "Principal Engineer", "Senior Engineer", "Software Engineer", "Sales Engineer", "System Engineer", "Systems Engineer", "Chief Engineer", "Engineer",
        "Senior Consultant", "Principal Consultant", "Consultant", "Senior Advisor", "Advisor", "Specialist", "Coordinator", "Supervisor", "Representative", "Associate", "Analyst", "Architect", "Researcher", "Fellow",
        "Office Manager", "Operations Manager", "Regional Manager", "Creative Director", "Nurse Practitioner", "Registered Nurse",
        "Technical Support Specialist", "Customer Service Representative", "HR Business Partner", "Quality Assurance Engineer",
        "Attorney at Law", "Notary Public", "Financial Adviser", "Adviser", "Realtor", "Conveyancer", "Solicitor", "Barrister", "Chairman",
        "CEO", "COO", "CFO", "CTO", "CIO", "CMO", "CSO", "EVP", "SVP", "VP", "GM", "GL",

        // Chinese (Simplified/Traditional) titles
        "董事长", "副董事长", "总经理", "副总经理", "执行董事", "董事", "监事",
        "首席执行官", "首席运营官", "首席财务官", "首席技术官",
        "事业部总经理", "部门经理", "销售经理", "市场经理", "技术经理", "项目经理", "产品经理", "客户经理", "大区经理", "区域经理",
        "总监", "副总监", "技术总监", "销售总监", "市场总监", "财务总监", "运营总监", "设计总监",
        "经理", "副经理", "主管", "处长", "副处长", "科长", "副科长", "股长", "工程师", "高级工程师", "总工程师", "架构师", "顾问", "资深顾问", "合伙人", "创始人",
        "董事長", "副董事長", "總經理", "副總經理", "執行長", "營運長", "財務長", "技術長", "總監", "協理", "副協理", "資深經理", "專案經理", "業務經理", "經理", "副理", "襄理", "組長", "工程師", "資深工程師"
    ).sortedByDescending { it.length }

    // English title head nouns (used by DeptTitleExtractor only when preferredLang == "en")
    val EN_TITLE_HEAD_NOUNS = listOf(
        "Officer", "Director", "Manager", "Engineer", "Architect", "President",
        "Consultant", "Analyst", "Specialist", "Counsel", "Lead", "Advisor",
        "Partner", "Associate", "Executive", "Coordinator", "Supervisor", "Representative",
        "Developer", "Designer", "Scientist", "Researcher", "Accountant", "Administrator",
        "Controller", "Strategist", "Planner", "Producer", "Editor", "Attorney",
        "Auditor", "Recruiter", "Technician", "Programmer", "Secretary", "Assistant",
        "Chairman", "Chairwoman", "Chairperson", "Principal", "Owner", "Founder",
        "Co-Founder", "Instructor", "Professor", "Lecturer", "Physician", "Treasurer",
        "Superintendent", "Liaison", "Practitioner",
        "Facilitator", "Estimator", "Inspector", "Investigator", "Curator", "Mediator",
        "Moderator", "Translator", "Evaluator", "Examiner", "Educator", "Negotiator",
        "Mentor", "Registrar", "Archivist", "Economist", "Therapist", "Pharmacist",
        "Psychologist", "Receptionist", "Journalist", "Technologist", "Publicist", "Chemist",
        "Biologist", "Geologist", "Trainer", "Buyer", "Dispatcher", "Reporter",
        "Writer", "Organizer", "Scheduler", "Surveyor", "Appraiser", "Underwriter",
        "Adjuster", "Photographer", "Teacher", "Lawyer", "Merchandiser", "Copywriter",
        "Statistician", "Clinician", "Librarian", "Electrician", "Attendant", "Agent",
        "Intern", "Clerk", "Trainee", "Notary", "Actuary", "Detective",
        "Nurse", "Foreman"
    )

    // English title modifiers (used by DeptTitleExtractor only when preferredLang == "en")
    val EN_TITLE_MODIFIERS = listOf(
        "Senior", "Principal", "Lead", "Chief", "Associate", "Assistant",
        "Managing", "Executive", "Deputy", "Vice", "General", "Regional",
        "Staff", "Junior", "Technical", "Global",
        "Corporate", "Group", "National", "Area", "Interim", "Acting",
        "Strategic", "Enterprise", "Founding", "Honorary", "Visiting", "Distinguished",
        "Sr.", "Jr.", "Sr", "Jr"
    )

    // English leading function words (used by DeptTitleExtractor only when preferredLang == "en")
    val EN_TITLE_FUNCTION_WORDS = listOf(
        "Sales", "Design", "Account", "Support", "Training", "Audit", "Testing", "Process"
    )

    // Chinese title suffixes (used by DeptTitleExtractor for zh-CN/zh-TW, longest-first, 193 entries)
    val ZH_TITLE_SUFFIXES = listOf(
        "总经理", "總經理", "董事长", "董事長", "理事长", "理事長", "负责人", "負責人",
        "创始人", "創始人", "創辦人", "创办人", "合伙人", "合夥人", "执行长", "執行長",
        "技术长", "技術長", "财务长", "財務長", "营运长", "營運長", "资讯长", "資訊長",
        "行销长", "行銷長", "执行官", "執行官", "信息官", "資訊官", "技术官", "技術官",
        "工程师", "工程師", "架构师", "架構師", "会计师", "會計師", "分析师", "分析師",
        "研究员", "研究員", "设计师", "設計師", "经纪人", "經紀人", "科学家", "科學家",
        "总监", "總監", "经理", "經理", "总裁", "總裁", "副总", "副總",
        "协理", "協理", "董事", "主管", "助理", "副理", "襄理", "特助",
        "总工", "總工", "部长", "部長", "处长", "處長", "科长", "科長",
        "课长", "課長", "股长", "股長", "组长", "組長", "院长", "院長",
        "厂长", "廠長", "所长", "所長", "局长", "局長", "校长", "校長",
        "店长", "店長", "主任", "主席", "书记", "書記", "会长", "會長",
        "干事", "幹事", "代表", "秘书", "秘書", "顾问", "顧問", "专员",
        "專員", "专家", "專家", "律师", "律師", "医师", "醫師", "药师",
        "藥師", "技师", "技師", "编辑", "編輯", "主编", "主編", "督导",
        "督導", "教授", "讲师", "講師",
        "协办", "協辦", "主办", "主辦", "经办", "經辦", "办事员", "辦事員",
        "总师", "總師", "总设计", "總設計", "技术员", "技術員", "技工",
        "高级工", "高級工", "中级工", "中級工", "初级工", "初級工",
        "评审员", "評審員", "核查员", "核查員", "审核员", "審核員", "稽核员", "稽核員",
        "检验员", "檢驗員", "检查员", "檢查員", "管理员", "管理員", "操作员", "操作員",
        "调度员", "調度員", "协调员", "協調員", "业务员", "業務員", "销售员", "銷售員",
        "采购员", "採購員", "检验师", "檢驗師", "规划师", "規劃師", "策划师", "策劃師",
        "企划师", "企劃師", "审计师", "審計師", "培训师", "培訓師",
        "领队", "領隊", "站长", "站長", "队长", "隊長", "班长", "班長", "工长", "工長"
    )

    // Chinese department suffixes (used by DeptTitleExtractor for zh-CN/zh-TW)
    val ZH_DEPT_KEYWORDS = listOf(
        "中心", "小組", "小组", "组", "組", "辦公室", "办公室",
        "队", "隊", "站", "办", "辦", "科室", "办公厅", "辦公廳"
    )

    // Standalone Japanese titles (used by DeptTitleExtractor only when preferredLang == "ja")
    val JA_STANDALONE_TITLES = setOf(
        "技師長", "技師", "店長", "副店長", "館長", "校長", "教頭", "組長", "部長心得", "課長心得", "部長代行", "課長代行",
        "スーパーバイザー", "アシスタント", "プランナー", "デザイナー", "支配人", "事務長", "事務員",
        "看護師", "看護師長", "薬剤師", "管理薬剤師", "通訳",
        "統括", "主担", "寮務長", "主幹部員", "現場代理人", "ダイレクター", "編集長", "副編集長",
        "上席主幹", "幹部職"
    )

    // Common Japanese compound title suffixes (used by DeptTitleExtractor for ja, longest-first)
    val JA_BASE_TITLE_SUFFIXES = listOf(
        "スーパーバイザー", "コーディネーター",
        "ストラテジスト", "スペシャリスト", "コンサルタント", "プロデューサー",
        "プリンシパル", "アソシエイト", "アーキテクト", "アシスタント", "マネージャー", "ディレクター", "アドバイザー", "エキスパート",
        "アナリスト", "デザイナー", "プランナー", "パートナー", "センター長", "グループ長", "チーム長", "マネジャー", "マネージャ", "エンジニア",
        "部長代行", "課長代行", "所長代理", "課長補佐", "課長代理", "部長補佐", "部長代理", "長代理", "執行役員", "リーダー",
        "責任者", "技術者", "担当者", "担当員", "技師長", "本部長", "支店長", "支社長", "工場長", "取締役", "監査役", "理事長", "執行役", "事務長", "支配人", "研究員", "検査官", "調査官", "担当官", "技術職", "総合職", "管理職", "一般職", "事務員", "リード", "チーフ", "リーダ", "編集長",
        "社長", "会長", "顧問", "参与", "店長", "校長", "教頭", "班長", "組長", "館長", "園長", "署長", "院長", "担当", "課長", "部長", "室長", "局長", "所長", "係長", "次長", "主任", "統括", "技師", "専任"
    )
}
