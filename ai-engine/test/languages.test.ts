import assert from "node:assert/strict";
import { test } from "node:test";
import { withSaidNeeds } from "../src/agents/needs.ts";
import { tripFooter, words } from "../src/agents/words.ts";
import { Desire } from "../src/brain/brain.ts";
import { desire, item } from "./helpers.ts";

const TRAVELLERS = ["fr", "en", "es", "de", "it", "pt", "nl"] as const;

test("what the program writes itself is in the traveller's own language", () => {
  for (const pick of [(l: Desire["language"]) => words(l).fromMap, (l: Desire["language"]) => words(l).near("X"), (l: Desire["language"]) => tripFooter([item(1, { kind: "GUIDE" })], [], l)]) {
    assert.equal(new Set(TRAVELLERS.map(pick)).size, TRAVELLERS.length);
  }
  const kinds = Object.keys(words("en").kinds).sort();
  for (const l of Desire.shape.language.options) assert.deepEqual(Object.keys(words(l).kinds).sort(), kinds, l);
});

test("a need said in words is heard in each of them", () => {
  const needs = (m: string) => withSaidNeeds(desire({ intent: "question" }), m).needs;
  for (const m of ["Où changer des euros ?", "Where can I change money near the square?", "¿Dónde cambiar dinero?", "Wo kann ich Geld wechseln?", "Dove posso cambiare soldi?", "Onde posso trocar dinheiro?", "Waar kan ik geld wisselen?"]) assert.deepEqual(needs(m), ["exchange"], m);
  for (const m of ["Où manger ce soir ?", "Where can we eat tonight?", "¿Dónde podemos cenar?", "Wo können wir heute Abend essen?", "Cerco un ristorante", "Onde jantar?", "Waar kunnen we vanavond eten?"]) assert.deepEqual(needs(m), ["eat"], m);
  for (const m of ["What is Fassi cuisine?", "Wie ist das Wetter?", "Che tempo fa?", "Is Morocco safe?"]) assert.deepEqual(needs(m), [], m);
});
