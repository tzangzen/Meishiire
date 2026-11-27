// Auto-generated from legacy_cases.json - DO NOT EDIT MANUALLY
const legacyCases = [
  {
    "id": "case_001",
    "image_filename": "case_001.jpg",
    "set": "val",
    "category": "日本姓名",
    "feature": "半角空格",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "dept": "営業部",
        "ti": "課長",
        "name": "山田 太郎",
        "kana": "",
        "tel": "TEL: 03-1234-5678",
        "addr": "〒100-0005 東京都千代田区丸の内1-1-1"
      },
      "lines": [
        "株式会社サンプル",
        "営業部",
        "課長",
        "山田 太郎",
        "TEL: 03-1234-5678",
        "〒100-0005 東京都千代田区丸の内1-1-1"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "dept": "営業部",
      "ti": "課長",
      "name": "山田 太郎",
      "kana": "",
      "tel": "TEL: 03-1234-5678",
      "addr": "〒100-0005 東京都千代田区丸の内1-1-1"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "営業部",
      "title": "課長",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "〒100-0005 東京都千代田区丸の内1-1-1",
      "extraNotes": ""
    }
  },
  {
    "id": "case_002",
    "image_filename": "case_002.jpg",
    "set": "tune",
    "category": "日本姓名",
    "feature": "全角空格(竖排)",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "dept": "総務部",
        "ti": "主任",
        "name": "山田 太郎",
        "kana": "",
        "tel": "03-1234-5678",
        "addr": "東京都千代田区丸の内1-1-1",
        "vert": true
      },
      "lines": [
        "株式会社サンプル",
        "総務部",
        "主任",
        "山田 太郎",
        "03-1234-5678",
        "東京都千代田区丸の内1-1-1"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "dept": "総務部",
      "ti": "主任",
      "name": "山田 太郎",
      "kana": "",
      "tel": "03-1234-5678",
      "addr": "東京都千代田区丸の内1-1-1",
      "vert": true
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "総務部",
      "title": "主任",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "東京都千代田区丸の内1-1-1",
      "extraNotes": ""
    }
  },
  {
    "id": "case_003",
    "image_filename": "case_003.jpg",
    "set": "tune",
    "category": "日本姓名",
    "feature": "无空格+有注音",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田太郎",
        "kana": "やまだ たろう",
        "tel": "03-1234-5678",
        "addr": "〒100-0005 東京都千代田区丸の内1-1-1"
      },
      "lines": [
        "株式会社サンプル",
        "山田太郎",
        "やまだ たろう",
        "03-1234-5678",
        "〒100-0005 東京都千代田区丸の内1-1-1"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田太郎",
      "kana": "やまだ たろう",
      "tel": "03-1234-5678",
      "addr": "〒100-0005 東京都千代田区丸の内1-1-1"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "やまだ",
      "firstNameKana": "たろう",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "〒100-0005 東京都千代田区丸の内1-1-1",
      "extraNotes": ""
    }
  },
  {
    "id": "case_004",
    "image_filename": "case_004.jpg",
    "set": "val",
    "category": "日本姓名",
    "feature": "叠字々+注音",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "佐々木健一",
        "kana": "ささき けんいち",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "佐々木健一",
        "ささき けんいち",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "佐々木健一",
      "kana": "ささき けんいち",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "佐々木",
      "firstName": "健一",
      "lastNameKana": "ささき",
      "firstNameKana": "けんいち",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_005",
    "image_filename": "case_005.jpg",
    "set": "tune",
    "category": "日本姓名",
    "feature": "3字姓+无空格无注音",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "小野寺誠",
        "kana": "",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "小野寺誠",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "小野寺誠",
      "kana": "",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "小野寺",
      "firstName": "誠",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_006",
    "image_filename": "case_006.jpg",
    "set": "tune",
    "category": "日本姓名",
    "feature": "3字姓+有注音",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "長谷川花子",
        "kana": "はせがわ はなこ",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "長谷川花子",
        "はせがわ はなこ",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "長谷川花子",
      "kana": "はせがわ はなこ",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "長谷川",
      "firstName": "花子",
      "lastNameKana": "はせがわ",
      "firstNameKana": "はなこ",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_007",
    "image_filename": "case_007.jpg",
    "set": "val",
    "category": "日本姓名",
    "feature": "异体字(髙)+无注音",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "髙橋健",
        "kana": "",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "髙橋健",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "髙橋健",
      "kana": "",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "髙橋",
      "firstName": "健",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_008",
    "image_filename": "case_008.jpg",
    "set": "tune",
    "category": "日本姓名",
    "feature": "异体字(邉)+无注音",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "渡邉美咲",
        "kana": "",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "渡邉美咲",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "渡邉美咲",
      "kana": "",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "渡邉",
      "firstName": "美咲",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_009",
    "image_filename": "case_009.jpg",
    "set": "tune",
    "category": "日本姓名",
    "feature": "连写整串注音",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "田中誠一",
        "kana": "たなかせいいち",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "田中誠一",
        "たなかせいいち",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "田中誠一",
      "kana": "たなかせいいち",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "田中",
      "firstName": "誠一",
      "lastNameKana": "たなか",
      "firstNameKana": "せいいち",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_010",
    "image_filename": "case_010.jpg",
    "set": "val",
    "category": "日本姓名",
    "feature": "含ノ/ヶ姓氏",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "一ノ瀬翔",
        "subName": "(同測: 茅ヶ崎彩)",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "一ノ瀬翔",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "一ノ瀬翔",
      "subName": "(同測: 茅ヶ崎彩)",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "一ノ瀬",
      "firstName": "翔",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_011",
    "image_filename": "case_011.jpg",
    "set": "tune",
    "category": "日本姓名",
    "feature": "片假名外国人名",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "グローバル株式会社",
        "name": "ジョン・スミス",
        "tel": "03-1234-5678"
      },
      "lines": [
        "グローバル株式会社",
        "ジョン・スミス",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "グローバル株式会社",
      "name": "ジョン・スミス",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "スミス",
      "firstName": "ジョン",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "グローバル株式会社",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_012",
    "image_filename": "case_012.jpg",
    "set": "tune",
    "category": "日本姓名",
    "feature": "汉字名附带罗马字",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田太郎 Taro Yamada",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "山田太郎 Taro Yamada",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田太郎 Taro Yamada",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_013",
    "image_filename": "case_013.jpg",
    "set": "val",
    "category": "日本姓名",
    "feature": "末尾带敬称様",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 太郎様",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "山田 太郎様",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 太郎様",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_014",
    "image_filename": "case_014.jpg",
    "set": "tune",
    "category": "日本姓名",
    "feature": "首字含敬称字(氏/君/殿)",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "氏家 太郎",
        "subName": "君島 花子 / 殿村 一郎",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "氏家 太郎",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "氏家 太郎",
      "subName": "君島 花子 / 殿村 一郎",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "氏家",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_015",
    "image_filename": "case_015.jpg",
    "set": "tune",
    "category": "日本姓名",
    "feature": "名字含机构字(省)",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 省吾",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "山田 省吾",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 省吾",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "省吾",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_016",
    "image_filename": "case_016.jpg",
    "set": "val",
    "category": "日本姓名",
    "feature": "姓名混入省厅机构词",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "経済産業省",
        "name": "経済産業省 山田太郎",
        "tel": "03-1234-5678"
      },
      "lines": [
        "経済産業省",
        "経済産業省 山田太郎",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "経済産業省",
      "name": "経済産業省 山田太郎",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "経済産業省",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_017",
    "image_filename": "case_017.jpg",
    "set": "tune",
    "category": "日本姓名",
    "feature": "姓名混入株式会社",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社ABC",
        "name": "株式会社ABC 山田太郎",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社ABC",
        "株式会社ABC 山田太郎",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社ABC",
      "name": "株式会社ABC 山田太郎",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社ABC",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_018",
    "image_filename": "case_018.jpg",
    "set": "tune",
    "category": "日本姓名",
    "feature": "兼容汉字 﨑(U+FA11)",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "﨑山 健",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "﨑山 健",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "﨑山 健",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "﨑山",
      "firstName": "健",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_019",
    "image_filename": "case_019.jpg",
    "set": "val",
    "category": "中文姓名",
    "feature": "简体单姓无空格",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "北京示例科技有限公司",
        "dept": "研发部",
        "ti": "总监",
        "name": "王小明",
        "tel": "010-88886666",
        "addr": "北京市海淀区中关村南大街1号"
      },
      "lines": [
        "北京示例科技有限公司",
        "研发部",
        "总监",
        "王小明",
        "010-88886666",
        "北京市海淀区中关村南大街1号"
      ]
    },
    "c": {
      "co": "北京示例科技有限公司",
      "dept": "研发部",
      "ti": "总监",
      "name": "王小明",
      "tel": "010-88886666",
      "addr": "北京市海淀区中关村南大街1号"
    },
    "expected": {
      "lastName": "王",
      "firstName": "小明",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "北京示例科技有限公司",
      "department": "研发部",
      "title": "总监",
      "phoneMain": "010-88886666",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "北京市海淀区中关村南大街1号",
      "extraNotes": ""
    }
  },
  {
    "id": "case_020",
    "image_filename": "case_020.jpg",
    "set": "tune",
    "category": "中文姓名",
    "feature": "简体复姓(欧阳/司马)",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "上海示例文化有限公司",
        "name": "欧阳娜娜",
        "subName": "(同测: 司马相如)",
        "tel": "021-66668888"
      },
      "lines": [
        "上海示例文化有限公司",
        "欧阳娜娜",
        "021-66668888"
      ]
    },
    "c": {
      "co": "上海示例文化有限公司",
      "name": "欧阳娜娜",
      "subName": "(同测: 司马相如)",
      "tel": "021-66668888"
    },
    "expected": {
      "lastName": "欧阳",
      "firstName": "娜娜",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "上海示例文化有限公司",
      "department": "",
      "title": "",
      "phoneMain": "021-66668888",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_021",
    "image_filename": "case_021.jpg",
    "set": "tune",
    "category": "中文姓名",
    "feature": "繁体单姓",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "台北範例股份有限公司",
        "name": "張大衛",
        "tel": "02-2345-6789",
        "addr": "台北市信義區信義路五段7號"
      },
      "lines": [
        "台北範例股份有限公司",
        "張大衛",
        "02-2345-6789",
        "台北市信義區信義路五段7號"
      ]
    },
    "c": {
      "co": "台北範例股份有限公司",
      "name": "張大衛",
      "tel": "02-2345-6789",
      "addr": "台北市信義區信義路五段7號"
    },
    "expected": {
      "lastName": "張",
      "firstName": "大衛",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "台北範例股份有限公司",
      "department": "",
      "title": "",
      "phoneMain": "02-2345-6789",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "台北市信義區信義路五段7號",
      "extraNotes": ""
    }
  },
  {
    "id": "case_022",
    "image_filename": "case_022.jpg",
    "set": "val",
    "category": "中文姓名",
    "feature": "港式繁体+括号粤拼",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "香港範例有限公司",
        "name": "陳大文 (Chan Tai Man)",
        "tel": "+852 2345 6789",
        "addr": "Room 101, 1/F, Example Tower, Central, Hong Kong"
      },
      "lines": [
        "香港範例有限公司",
        "陳大文 (Chan Tai Man)",
        "+852 2345 6789",
        "Room 101, 1/F, Example Tower, Central, Hong Kong"
      ]
    },
    "c": {
      "co": "香港範例有限公司",
      "name": "陳大文 (Chan Tai Man)",
      "tel": "+852 2345 6789",
      "addr": "Room 101, 1/F, Example Tower, Central, Hong Kong"
    },
    "expected": {
      "lastName": "陳",
      "firstName": "大文",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "香港範例有限公司",
      "department": "",
      "title": "",
      "phoneMain": "+852 2345 6789",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "Room 101, 1/F, Example Tower, Central, Hong Kong",
      "extraNotes": ""
    }
  },
  {
    "id": "case_023",
    "image_filename": "case_023.jpg",
    "set": "tune",
    "category": "中文姓名",
    "feature": "中点多字少数民族/译名",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "新疆示例贸易有限公司",
        "name": "阿不都热西提·买买提",
        "tel": "0991-8888888"
      },
      "lines": [
        "新疆示例贸易有限公司",
        "阿不都热西提·买买提",
        "0991-8888888"
      ]
    },
    "c": {
      "co": "新疆示例贸易有限公司",
      "name": "阿不都热西提·买买提",
      "tel": "0991-8888888"
    },
    "expected": {
      "lastName": "阿不都热西提·买买提",
      "firstName": "",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "新疆示例贸易有限公司",
      "department": "",
      "title": "",
      "phoneMain": "0991-8888888",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_024",
    "image_filename": "case_024.jpg",
    "set": "tune",
    "category": "中文姓名",
    "feature": "排印间距诱导误拆修复",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "深圳示例科技有限公司",
        "name": "王小 明",
        "tel": "0755-88889999"
      },
      "lines": [
        "深圳示例科技有限公司",
        "王小 明",
        "0755-88889999"
      ]
    },
    "c": {
      "co": "深圳示例科技有限公司",
      "name": "王小 明",
      "tel": "0755-88889999"
    },
    "expected": {
      "lastName": "王",
      "firstName": "小明",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "深圳示例科技有限公司",
      "department": "",
      "title": "",
      "phoneMain": "0755-88889999",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_025",
    "image_filename": "case_025.jpg",
    "set": "val",
    "category": "韩国姓名",
    "feature": "韩文汉字单姓与复姓",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "韓国サンプル株式会社",
        "name": "南宮民",
        "subName": "(同測: 金民秀)",
        "tel": "+82 2 1234 5678"
      },
      "lines": [
        "韓国サンプル株式会社",
        "南宮民",
        "+82 2 1234 5678"
      ]
    },
    "c": {
      "co": "韓国サンプル株式会社",
      "name": "南宮民",
      "subName": "(同測: 金民秀)",
      "tel": "+82 2 1234 5678"
    },
    "expected": {
      "lastName": "南宮",
      "firstName": "民",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "韓国サンプル株式会社",
      "department": "",
      "title": "",
      "phoneMain": "+82 2 1234 5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_026",
    "image_filename": "case_026.jpg",
    "set": "tune",
    "category": "韩国姓名",
    "feature": "纯谚文(Hangul)",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "한국샘플주식회사",
        "ti": "팀장",
        "name": "김민수",
        "tel": "010-1234-5678",
        "addr": "04524 서울특별시 중구 세종대로 110"
      },
      "lines": [
        "한국샘플주식회사",
        "팀장",
        "김민수",
        "010-1234-5678",
        "04524 서울특별시 중구 세종대로 110"
      ]
    },
    "c": {
      "co": "한국샘플주식회사",
      "ti": "팀장",
      "name": "김민수",
      "tel": "010-1234-5678",
      "addr": "04524 서울특별시 중구 세종대로 110"
    },
    "expected": {
      "lastName": "김",
      "firstName": "민수",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "한국샘플주식회사",
      "department": "",
      "title": "팀장",
      "phoneMain": "010-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "04524 서울특별시 중구 세종대로 110",
      "extraNotes": ""
    }
  },
  {
    "id": "case_027",
    "image_filename": "case_027.jpg",
    "set": "tune",
    "category": "西方姓名",
    "feature": "标准西方名在前姓在后",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "Sample Corp.",
        "ti": "Product Manager",
        "name": "Taro Yamada",
        "tel": "+1 415 555 0199",
        "email": "taro@example.com"
      },
      "lines": [
        "Sample Corp.",
        "Product Manager",
        "Taro Yamada",
        "+1 415 555 0199",
        "taro@example.com"
      ]
    },
    "c": {
      "co": "Sample Corp.",
      "ti": "Product Manager",
      "name": "Taro Yamada",
      "tel": "+1 415 555 0199",
      "email": "taro@example.com"
    },
    "expected": {
      "lastName": "Yamada",
      "firstName": "Taro",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "Sample Corp.",
      "department": "",
      "title": "Product Manager",
      "phoneMain": "+1 415 555 0199",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "taro@example.com",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_028",
    "image_filename": "case_028.jpg",
    "set": "val",
    "category": "西方姓名",
    "feature": "全大写词判定为姓",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "Sample Corp.",
        "ti": "Engineer",
        "name": "YAMADA Taro",
        "tel": "+81 3 1234 5678"
      },
      "lines": [
        "Sample Corp.",
        "Engineer",
        "YAMADA Taro",
        "+81 3 1234 5678"
      ]
    },
    "c": {
      "co": "Sample Corp.",
      "ti": "Engineer",
      "name": "YAMADA Taro",
      "tel": "+81 3 1234 5678"
    },
    "expected": {
      "lastName": "YAMADA",
      "firstName": "Taro",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "Sample Corp.",
      "department": "",
      "title": "Engineer",
      "phoneMain": "+81 3 1234 5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_029",
    "image_filename": "case_029.jpg",
    "set": "tune",
    "category": "西方姓名",
    "feature": "逗号倒置(姓, 名)",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "Global Solutions Inc.",
        "ti": "Director",
        "name": "Smith, John",
        "tel": "+1 212 555 0143"
      },
      "lines": [
        "Global Solutions Inc.",
        "Director",
        "Smith, John",
        "+1 212 555 0143"
      ]
    },
    "c": {
      "co": "Global Solutions Inc.",
      "ti": "Director",
      "name": "Smith, John",
      "tel": "+1 212 555 0143"
    },
    "expected": {
      "lastName": "Smith",
      "firstName": "John",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "Global Solutions Inc.",
      "department": "",
      "title": "Director",
      "phoneMain": "+1 212 555 0143",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_030",
    "image_filename": "case_030.jpg",
    "set": "tune",
    "category": "西方姓名",
    "feature": "贵族前缀(van/von/de)",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "Vienna Music GmbH",
        "name": "Ludwig van Beethoven",
        "tel": "+49 30 123456"
      },
      "lines": [
        "Vienna Music GmbH",
        "Ludwig van Beethoven",
        "+49 30 123456"
      ]
    },
    "c": {
      "co": "Vienna Music GmbH",
      "name": "Ludwig van Beethoven",
      "tel": "+49 30 123456"
    },
    "expected": {
      "lastName": "van Beethoven",
      "firstName": "Ludwig",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "Vienna Music GmbH",
      "department": "",
      "title": "",
      "phoneMain": "+49 30 123456",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_031",
    "image_filename": "case_031.jpg",
    "set": "val",
    "category": "西方姓名",
    "feature": "西葡双姓结构",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "Madrid Tech S.A.",
        "name": "María García López",
        "tel": "+34 91 123 4567"
      },
      "lines": [
        "Madrid Tech S.A.",
        "María García López",
        "+34 91 123 4567"
      ]
    },
    "c": {
      "co": "Madrid Tech S.A.",
      "name": "María García López",
      "tel": "+34 91 123 4567"
    },
    "expected": {
      "lastName": "García López",
      "firstName": "María",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "Madrid Tech S.A.",
      "department": "",
      "title": "",
      "phoneMain": "+34 91 123 4567",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_032",
    "image_filename": "case_032.jpg",
    "set": "tune",
    "category": "西方姓名",
    "feature": "代际后缀(Jr./III)",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "Boston Legal LLC",
        "name": "John Smith Jr.",
        "tel": "+1 617 555 0188"
      },
      "lines": [
        "Boston Legal LLC",
        "John Smith Jr.",
        "+1 617 555 0188"
      ]
    },
    "c": {
      "co": "Boston Legal LLC",
      "name": "John Smith Jr.",
      "tel": "+1 617 555 0188"
    },
    "expected": {
      "lastName": "Smith Jr.",
      "firstName": "John",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "Boston Legal LLC",
      "department": "",
      "title": "",
      "phoneMain": "+1 617 555 0188",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_033",
    "image_filename": "case_033.jpg",
    "set": "tune",
    "category": "西方姓名",
    "feature": "前缀称谓与末尾学位",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "Berlin Clinic AG",
        "ti": "Chief Physician",
        "name": "Dr. Anna Weber MD",
        "tel": "+49 30 987654"
      },
      "lines": [
        "Berlin Clinic AG",
        "Chief Physician",
        "Dr. Anna Weber MD",
        "+49 30 987654"
      ]
    },
    "c": {
      "co": "Berlin Clinic AG",
      "ti": "Chief Physician",
      "name": "Dr. Anna Weber MD",
      "tel": "+49 30 987654"
    },
    "expected": {
      "lastName": "Weber",
      "firstName": "Anna",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "Berlin Clinic AG",
      "department": "",
      "title": "Chief Physician / Dr. / MD",
      "phoneMain": "+49 30 987654",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_034",
    "image_filename": "case_034.jpg",
    "set": "val",
    "category": "西方姓名",
    "feature": "单一单词姓名",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "Studio Arts Inc.",
        "name": "Madonna",
        "tel": "+1 310 555 0100"
      },
      "lines": [
        "Studio Arts Inc.",
        "Madonna",
        "+1 310 555 0100"
      ]
    },
    "c": {
      "co": "Studio Arts Inc.",
      "name": "Madonna",
      "tel": "+1 310 555 0100"
    },
    "expected": {
      "lastName": "Madonna",
      "firstName": "",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "Studio Arts Inc.",
      "department": "",
      "title": "",
      "phoneMain": "+1 310 555 0100",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_035",
    "image_filename": "case_035.jpg",
    "set": "tune",
    "category": "电话传真",
    "feature": "带TEL标签与区号括号",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "佐藤 健",
        "tel": "TEL: (03) 1234-5678",
        "addr": "〒100-0005 東京都千代田区丸の内1-1-1"
      },
      "lines": [
        "株式会社サンプル",
        "佐藤 健",
        "TEL: (03) 1234-5678",
        "〒100-0005 東京都千代田区丸の内1-1-1"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "佐藤 健",
      "tel": "TEL: (03) 1234-5678",
      "addr": "〒100-0005 東京都千代田区丸の内1-1-1"
    },
    "expected": {
      "lastName": "佐藤",
      "firstName": "健",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "〒100-0005 東京都千代田区丸の内1-1-1",
      "extraNotes": ""
    }
  },
  {
    "id": "case_036",
    "image_filename": "case_036.jpg",
    "set": "tune",
    "category": "电话传真",
    "feature": "全角数字与全角连字符",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "佐藤 健",
        "tel": "０３－１２３４－５６７８"
      },
      "lines": [
        "株式会社サンプル",
        "佐藤 健",
        "０３－１２３４－５６７８"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "佐藤 健",
      "tel": "０３－１２３４－５６７８"
    },
    "expected": {
      "lastName": "佐藤",
      "firstName": "健",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_037",
    "image_filename": "case_037.jpg",
    "set": "val",
    "category": "电话传真",
    "feature": "国际格式含国内冠码(0)",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "佐藤 健",
        "tel": "+81 (0)3 1234 5678"
      },
      "lines": [
        "株式会社サンプル",
        "佐藤 健",
        "+81 (0)3 1234 5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "佐藤 健",
      "tel": "+81 (0)3 1234 5678"
    },
    "expected": {
      "lastName": "佐藤",
      "firstName": "健",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "+81 3 1234 5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_038",
    "image_filename": "case_038.jpg",
    "set": "tune",
    "category": "电话传真",
    "feature": "末尾带分机号(内線/ext)",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "佐藤 健",
        "tel": "03-1234-5678 (内線 123)"
      },
      "lines": [
        "株式会社サンプル",
        "佐藤 健",
        "03-1234-5678 (内線 123)"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "佐藤 健",
      "tel": "03-1234-5678 (内線 123)"
    },
    "expected": {
      "lastName": "佐藤",
      "firstName": "健",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_039",
    "image_filename": "case_039.jpg",
    "set": "tune",
    "category": "电话传真",
    "feature": "0120免费电话过滤",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "佐藤 健",
        "tel": "TEL: 0120-123-456"
      },
      "lines": [
        "株式会社サンプル",
        "佐藤 健",
        "TEL: 0120-123-456"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "佐藤 健",
      "tel": "TEL: 0120-123-456"
    },
    "expected": {
      "lastName": "佐藤",
      "firstName": "健",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_040",
    "image_filename": "case_040.jpg",
    "set": "val",
    "category": "电话传真",
    "feature": "国际号码带空格格式",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "亚太示范有限公司",
        "name": "林 志明",
        "tel": "+86 138 0013 8000",
        "fax": "Tel2: +886 2 2345 6789"
      },
      "lines": [
        "亚太示范有限公司",
        "林 志明",
        "+86 138 0013 8000",
        "Tel2: +886 2 2345 6789"
      ]
    },
    "c": {
      "co": "亚太示范有限公司",
      "name": "林 志明",
      "tel": "+86 138 0013 8000",
      "fax": "Tel2: +886 2 2345 6789"
    },
    "expected": {
      "lastName": "林",
      "firstName": "志明",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "亚太示范有限公司",
      "department": "",
      "title": "",
      "phoneMain": "+86 138 0013 8000",
      "phoneDirect": "+886 2 2345 6789",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_041",
    "image_filename": "case_041.jpg",
    "set": "tune",
    "category": "电话传真",
    "feature": "OCR携帯标签归位手机栏",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "佐藤 健",
        "tel": "携帯: 090-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "佐藤 健",
        "携帯: 090-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "佐藤 健",
      "tel": "携帯: 090-1234-5678"
    },
    "expected": {
      "lastName": "佐藤",
      "firstName": "健",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "",
      "phoneDirect": "",
      "phoneMobile": "090-1234-5678",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_042",
    "image_filename": "case_042.jpg",
    "set": "tune",
    "category": "电话传真",
    "feature": "传真与电话同号去重",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "佐藤 健",
        "tel": "TEL: 03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "佐藤 健",
        "TEL: 03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "佐藤 健",
      "tel": "TEL: 03-1234-5678"
    },
    "expected": {
      "lastName": "佐藤",
      "firstName": "健",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_043",
    "image_filename": "case_043.jpg",
    "set": "val",
    "category": "邮箱网址",
    "feature": "带mailto前缀与大写域名",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 太郎",
        "tel": "03-1234-5678",
        "email": "mailto:Taro@Example.CO.JP"
      },
      "lines": [
        "株式会社サンプル",
        "山田 太郎",
        "03-1234-5678",
        "mailto:Taro@Example.CO.JP"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 太郎",
      "tel": "03-1234-5678",
      "email": "mailto:Taro@Example.CO.JP"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "Taro@example.co.jp",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_044",
    "image_filename": "case_044.jpg",
    "set": "tune",
    "category": "邮箱网址",
    "feature": "防爬文字(at)恢复",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 太郎",
        "email": "Email: taro (at) example.com"
      },
      "lines": [
        "株式会社サンプル",
        "山田 太郎",
        "Email: taro (at) example.com"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 太郎",
      "email": "Email: taro (at) example.com"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "taro@example.com",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_045",
    "image_filename": "case_045.jpg",
    "set": "tune",
    "category": "邮箱网址",
    "feature": "社交账号@开头无域名",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 太郎",
        "email": "Mail: @taro_yamada"
      },
      "lines": [
        "株式会社サンプル",
        "山田 太郎",
        "Mail: @taro_yamada"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 太郎",
      "email": "Mail: @taro_yamada"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_046",
    "image_filename": "case_046.jpg",
    "set": "val",
    "category": "邮箱网址",
    "feature": "带HP:前缀且无https协议",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 太郎",
        "web": "HP: www.example.co.jp"
      },
      "lines": [
        "株式会社サンプル",
        "山田 太郎",
        "HP: www.example.co.jp"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 太郎",
      "web": "HP: www.example.co.jp"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "www.example.co.jp",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_047",
    "image_filename": "case_047.jpg",
    "set": "tune",
    "category": "邮箱网址",
    "feature": "社交媒体网址过滤",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 太郎",
        "web": "URL: https://twitter.com/xxxx"
      },
      "lines": [
        "株式会社サンプル",
        "山田 太郎",
        "URL: https://twitter.com/xxxx"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 太郎",
      "web": "URL: https://twitter.com/xxxx"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_048",
    "image_filename": "case_048.jpg",
    "set": "tune",
    "category": "邮箱网址",
    "feature": "邮箱栏误填网址自动移位",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 太郎",
        "email": "E-mail: www.example.co.jp"
      },
      "lines": [
        "株式会社サンプル",
        "山田 太郎",
        "E-mail: www.example.co.jp"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 太郎",
      "email": "E-mail: www.example.co.jp"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "www.example.co.jp",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_049",
    "image_filename": "case_049.jpg",
    "set": "val",
    "category": "地址规范",
    "feature": "7位无连字符邮编规范化",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 太郎",
        "addr": "〒1000005 東京都千代田区丸の内1-1-1"
      },
      "lines": [
        "株式会社サンプル",
        "山田 太郎",
        "〒1000005 東京都千代田区丸の内1-1-1"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 太郎",
      "addr": "〒1000005 東京都千代田区丸の内1-1-1"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "〒100-0005 東京都千代田区丸の内1-1-1",
      "extraNotes": ""
    }
  },
  {
    "id": "case_050",
    "image_filename": "case_050.jpg",
    "set": "tune",
    "category": "地址规范",
    "feature": "地址尾部连带TEL/FAX行截断",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 太郎",
        "addr": "東京都千代田区丸の内1-1-1 TEL 03-1234-5678 FAX 03-1234-5679"
      },
      "lines": [
        "株式会社サンプル",
        "山田 太郎",
        "東京都千代田区丸の内1-1-1 TEL 03-1234-5678 FAX 03-1234-5679"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 太郎",
      "addr": "東京都千代田区丸の内1-1-1 TEL 03-1234-5678 FAX 03-1234-5679"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "東京都千代田区丸の内1-1-1",
      "extraNotes": ""
    }
  },
  {
    "id": "case_051",
    "image_filename": "case_051.jpg",
    "set": "tune",
    "category": "地址规范",
    "feature": "全角英数+数字间长音符ー转-",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 太郎",
        "addr": "〒１００－０００５ 東京都千代田区丸の内１ー１ー１ ＡＢＣビル５Ｆ"
      },
      "lines": [
        "株式会社サンプル",
        "山田 太郎",
        "〒１００－０００５ 東京都千代田区丸の内１ー１ー１ ＡＢＣビル５Ｆ"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 太郎",
      "addr": "〒１００－０００５ 東京都千代田区丸の内１ー１ー１ ＡＢＣビル５Ｆ"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "〒100-0005 東京都千代田区丸の内1-1-1 ABCビル5F",
      "extraNotes": ""
    }
  },
  {
    "id": "case_052",
    "image_filename": "case_052.jpg",
    "set": "val",
    "category": "地址规范",
    "feature": "建筑名片假名长音符ー保护",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 太郎",
        "addr": "東京都港区六本木ヒルズ森タワー１８階"
      },
      "lines": [
        "株式会社サンプル",
        "山田 太郎",
        "東京都港区六本木ヒルズ森タワー１８階"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 太郎",
      "addr": "東京都港区六本木ヒルズ森タワー１８階"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "",
      "phoneMain": "",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "東京都港区六本木ヒルズ森タワー18階",
      "extraNotes": ""
    }
  },
  {
    "id": "case_053",
    "image_filename": "case_053.jpg",
    "set": "tune",
    "category": "公司部门头衔",
    "feature": "公司名末尾夹带部门",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社ABC 営業部",
        "name": "山田 太郎",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社ABC 営業部",
        "山田 太郎",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社ABC 営業部",
      "name": "山田 太郎",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社ABC",
      "department": "営業部",
      "title": "",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_054",
    "image_filename": "case_054.jpg",
    "set": "tune",
    "category": "公司部门头衔",
    "feature": "复合头衔不拆分",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "ti": "代表取締役社長",
        "name": "山田 太郎",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "代表取締役社長",
        "山田 太郎",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "ti": "代表取締役社長",
      "name": "山田 太郎",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "代表取締役社長",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_055",
    "image_filename": "case_055.jpg",
    "set": "val",
    "category": "公司部门头衔",
    "feature": "斜线分隔多个头衔",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "ti": "営業部長／技術士",
        "name": "山田 太郎",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "営業部長／技術士",
        "山田 太郎",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "ti": "営業部長／技術士",
      "name": "山田 太郎",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "営業部長／技術士",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_056",
    "image_filename": "case_056.jpg",
    "set": "tune",
    "category": "公司部门头衔",
    "feature": "部门栏误填纯职位词",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル",
        "name": "山田 太郎",
        "dept": "部長",
        "tel": "03-1234-5678"
      },
      "lines": [
        "株式会社サンプル",
        "部長",
        "山田 太郎",
        "03-1234-5678"
      ]
    },
    "c": {
      "co": "株式会社サンプル",
      "name": "山田 太郎",
      "dept": "部長",
      "tel": "03-1234-5678"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "",
      "firstNameKana": "",
      "company": "株式会社サンプル",
      "department": "",
      "title": "部長",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "",
      "website": "",
      "address": "",
      "extraNotes": ""
    }
  },
  {
    "id": "case_057",
    "image_filename": "case_057.jpg",
    "set": "tune",
    "category": "双语名片",
    "feature": "日英双语并排印制",
    "origin": "legacy",
    "input": {
      "c": {
        "co": "株式会社サンプル / Sample Inc.",
        "dept": "営業部 / Sales Div.",
        "ti": "部長 / General Manager",
        "name": "山田 太郎",
        "subName": "Taro Yamada",
        "kana": "やまだ たろう",
        "tel": "TEL: 03-1234-5678",
        "email": "taro@example.co.jp",
        "addr": "〒100-0005 東京都千代田区丸の内1-1-1 / 1-1-1 Marunouchi, Chiyoda-ku, Tokyo"
      },
      "lines": [
        "株式会社サンプル / Sample Inc.",
        "営業部 / Sales Div.",
        "部長 / General Manager",
        "山田 太郎",
        "やまだ たろう",
        "TEL: 03-1234-5678",
        "taro@example.co.jp",
        "〒100-0005 東京都千代田区丸の内1-1-1 / 1-1-1 Marunouchi, Chiyoda-ku, Tokyo"
      ]
    },
    "c": {
      "co": "株式会社サンプル / Sample Inc.",
      "dept": "営業部 / Sales Div.",
      "ti": "部長 / General Manager",
      "name": "山田 太郎",
      "subName": "Taro Yamada",
      "kana": "やまだ たろう",
      "tel": "TEL: 03-1234-5678",
      "email": "taro@example.co.jp",
      "addr": "〒100-0005 東京都千代田区丸の内1-1-1 / 1-1-1 Marunouchi, Chiyoda-ku, Tokyo"
    },
    "expected": {
      "lastName": "山田",
      "firstName": "太郎",
      "lastNameKana": "やまだ",
      "firstNameKana": "たろう",
      "company": "株式会社サンプル",
      "department": "営業部",
      "title": "部長",
      "phoneMain": "03-1234-5678",
      "phoneDirect": "",
      "phoneMobile": "",
      "fax": "",
      "email": "taro@example.co.jp",
      "website": "",
      "address": "〒100-0005 東京都千代田区丸の内1-1-1",
      "extraNotes": ""
    }
  }
];

if (typeof module !== 'undefined' && module.exports) {
  module.exports = legacyCases;
}
if (typeof window !== 'undefined') {
  window.legacyCases = legacyCases;
}
