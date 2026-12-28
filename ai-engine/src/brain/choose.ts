import type { Config } from "../config.ts";
import { AlibabaBrain } from "./alibaba.ts";
import type { Brain } from "./brain.ts";
import { ClaudeBrain } from "./claude.ts";
import { LocalBrain } from "./local.ts";
import { OfflineBrain } from "./offline.ts";

export function brainOf(config: Config): Brain {
  switch (config.brain) {
    case "claude": return new ClaudeBrain(config.model);
    case "alibaba": return new AlibabaBrain(config.alibabaUrl, config.model, config.alibabaKey);
    case "local": return new LocalBrain(config.localUrl, config.model);
    case "offline": return new OfflineBrain();
  }
}
