import assert from "node:assert/strict";
import { test } from "node:test";
import { LISTS } from "../dev/mock-api.ts";
import { withoutUnknownNames } from "../src/agents/names.ts";
import { Boussole } from "../src/boussole.ts";
import { OfflineBrain } from "../src/brain/offline.ts";
import type { Item } from "../src/knowledge/catalog.ts";

const shown = (LISTS.landmarks as { id: string; name: string; zone: string; category: string; description: string }[])
  .map((l): Item => ({ ...l, kind: "LANDMARK", city: l.zone, price: 0, hourlyPrice: null, minutes: null, position: null, rating: null }));
const check = (text: string, declared: string[] = [], said = "") => withoutUnknownNames(text, declared, shown, said);

test("an unverified place is removed even when the model does not declare it", () => {
  for (const t of ["Dînez au restaurant Nomad.", "Dormez au Riad Yasmine.", "Visitez le musée Yves Saint Laurent.",
    "Have dinner at Nomad Restaurant.", "Nomad Restaurant is lovely.", "Un café au Café des Épices.", "Le Jardin Secret est superbe.",
    "Dormez au riad de la Bahia Bleue."]) assert.equal(check(t), "", t);
});

test("verified places keep their sentence, whatever the wording", () => {
  for (const t of ["Commencez par le Palais de la Bahia.", "Le palais Bahia est calme.", "Visit Bahia Palace early.", "The Majorelle Garden is blue.",
    "Le Jardin Majorelle vous attend.", "La mosquée Koutoubia se voit de loin.", "Les souks de Marrakech sont vivants.",
    "Un riad à Fès, un hammam, puis un bon restaurant.", "Les jardins et les palais du Maroc."]) assert.equal(check(t), t, t);
});

test("a declared name is checked in any script, and two entries do not make a third", () => {
  assert.equal(check("تعشوا في مطعم نوماد. رحلة سعيدة.", ["نوماد"]), "رحلة سعيدة.");
  assert.equal(check("Passez chez Le Trou au Mur. Bon voyage !", ["Le Trou au Mur"]), "Bon voyage !");
  assert.equal(check("Voyez le Palais Majorelle Bahia."), "");
});

test("the traveller's own hotel may be named", () => {
  assert.equal(check("Partez du Riad Yasmine à pied.", ["Riad Yasmine"], "je loge au riad yasmine"), "Partez du Riad Yasmine à pied.");
});

test("the whole engine applies it to the reply, the notes and the free moments", async () => {
  class Inventive extends OfflineBrain {
    override async traceQuest(...args: Parameters<OfflineBrain["traceQuest"]>) {
      const quest = await super.traceQuest(...args);
      const day = quest.itinerary!.days[0]!;
      day.note = "Une journée au Riad Yasmine.";
      day.stops[0]!.note = "Juste à côté du Café Clock.";
      day.stops.push({ key: null, title: "Dîner au restaurant Nomad", moment: "evening", note: null });
      return { ...quest, reply: "Voici votre voyage. Dormez au Riad Yasmine." };
    }
  }
  const answer = await new Boussole(new Inventive(), { all: async () => shown })
    .answer({ requestId: "r", conversationId: "c", clientId: "x", message: "2 jours à Marrakech", history: [] }, AbortSignal.timeout(1000));
  assert.ok(answer.reply.startsWith("Voici votre voyage."));
  assert.doesNotMatch(JSON.stringify(answer), /Yasmine|Clock|Nomad/);
});
