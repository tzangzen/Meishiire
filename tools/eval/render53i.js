#!/usr/bin/env node
// P53i 合成名片无头渲染入口（复用 render53.js）
if (!process.env.P53_LOGIC) {
  process.env.P53_LOGIC = "./synth53i_logic.js";
}
require("./render53.js");
