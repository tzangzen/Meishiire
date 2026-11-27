# Meishiire 基准评测集标注格式说明

`ground_truth.json` 为脱机评测标准答案集，顶层为 JSON 数组，每条用例对象规范字段如下：

- `id`: 用例唯一标识符（如 `case_001`、`case_200`，全局严格唯一，不可重复）
- `set`: 数据集切分，取值为 `"tune"`（调优集）或 `"val"`（验证/验收集）
- `category`: 用例分类（如 `日本姓名`、`合成扩充 (ja)`）
- `feature`: 版面或字段特征描述（如 `半角空格`、`多语言及长字段排印`）
- `image_filename`: 关联的图片文件名（如 `case_001.jpg`）
- `origin`: 样本来源批次，`"legacy"`（旧手写基础用例）或 `"fresh"`（合成扩充用例）
- `expected`: 期望解析出的结构化字段对象：
  - `lastName`: 姓氏
  - `firstName`: 名字
  - `lastNameKana`: 姓氏假名
  - `firstNameKana`: 名字假名
  - `company`: 公司名称
  - `department`: 部门信息
  - `title`: 职务/职称
  - `phoneMain`: 代表电话
  - `phoneDirect`: 直拨电话
  - `phoneMobile`: 移动电话
  - `fax`: 传真号码
  - `email`: 电子邮箱
  - `website`: 公司网址
  - `address`: 完整地址
  - `extraNotes`: 补充说明（缺省为空）
