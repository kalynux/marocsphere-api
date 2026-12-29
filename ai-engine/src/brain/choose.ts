import type { Config } from "../config.ts";
import { AlibabaBrain } from "./alibaba.ts";
import { BackupBrain } from "./backup.ts";
import type { Brain } from "./brain.ts";
import { ClaudeBrain } from "./claude.ts";
import { LocalBrain } from "./local.ts";
import { OfflineBrain } from "./offline.ts";

export function brainOf(config: Config): Brain {
  switch (config.brain) {
    case "claude": return new ClaudeBrain(config.model);
    case "alibaba": {
      const [brain, backup] = [config.model, config.backupModel].map((model) => model && new AlibabaBrain(config.alibabaUrl, model, config.alibabaKey));
      return brain && backup ? new BackupBrain(brain, backup) : brain as Brain;
    }
    case "local": return new LocalBrain(config.localUrl, config.model);
    case "offline": return new OfflineBrain();
  }
}
