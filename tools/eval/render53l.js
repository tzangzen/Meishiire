#!/usr/bin/env node
// P53l 合成名片无头渲染入口（复用 render53.js）
if (!process.env.P53_LOGIC) {
  process.env.P53_LOGIC = "./synth53l_logic.js";
}
require("./render53.js");
