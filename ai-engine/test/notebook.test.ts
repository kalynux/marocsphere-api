import assert from "node:assert/strict";
import { mkdtempSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { test } from "node:test";
import { DIALOGUES } from "../dev/dialogue-cases.ts";
import { CASES } from "../dev/exam-cases.ts";
import { type Entry, readNotebook, record } from "../dev/notebook.ts";

test("the notebook keeps new entries once, and neither personal data nor exam questions", (t) => {
  const folder = mkdtempSync(join(tmpdir(), "notebook-"));
  t.after(() => rmSync(folder, { recursive: true }));
  const file = join(folder, "training", "notebook.jsonl");
  const entry = (say: string, reply = "Mer7ba !"): Entry => ({ status: "corrected", say, reply });
  assert.deepEqual(record(file, [entry("Salam"), entry("salam !")]), { added: 1, left: ["already there"] });
  const { added, left } = record(file, [entry("Salam"), entry("mon mail est a.b@exemple.ma"), entry("appelle le 06 12 34 56 78"), entry("+212 612 345 678"),
    entry(CASES[0]!.message), entry(DIALOGUES[0]![1]!.say), entry("2 jours à Fès, budget 1 500 MAD")]);
  assert.equal(added, 1);
  assert.deepEqual(left, ["already there", "personal data", "personal data", "personal data", "a question of the exam or of the dialogues", "a question of the exam or of the dialogues"]);
  assert.equal(readNotebook(file).length, 2);
});
