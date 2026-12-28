import assert from "node:assert/strict";
import { test } from "node:test";
import { withoutFalseNearness } from "../src/agents/nearness.ts";
import { Boussole } from "../src/boussole.ts";
import { desire, item, quest, says } from "./helpers.ts";

const at = (n: number, name: string, lat: number, lng: number, city = "Marrakech") => item(n, { name, city, position: { lat, lng } });
const PLACES = [
  at(1, "Mosquée Koutoubia", 31.6241, -7.9936), at(2, "Médersa Ben Youssef", 31.632, -7.9861), at(3, "Place Jemaa el-Fna", 31.6258, -7.9891),
  at(4, "Souks de la médina", 31.63, -7.988), at(5, "Bab Boujloud", 34.0617, -4.984, "Fès"), item(6, { name: "Palais El Badi" }),
];
const left = (text: string, said = "") => withoutFalseNearness(text, PLACES, said);

test("the real failure: Ben Youssef is not next to the Koutoubia, and only that sentence leaves", async () => {
  const kept = "La, la mosquée Koutoubia, non-musulmin ma ydakhloch.";
  const reply = `${kept}\nIla bghiti chi haja, Médersa Ben Youssef 7daha — ancienne école coranique, w li machi mouslimin ydakhloh.`;
  const answer = await new Boussole(says(quest({ reply, used: ["L1"] }), desire({ intent: "question", language: "darija" })), { all: async () => PLACES })
    .answer({ requestId: "r", conversationId: "c", clientId: "x", message: "wach n9der ndkhol l koutoubia", history: [], lastItinerary: null }, AbortSignal.timeout(5_000));
  assert.equal(answer.reply, kept);
});

test("a false nearness leaves in every language", () => {
  for (const s of [
    "La Médersa Ben Youssef est juste à côté de la Koutoubia.", "La Koutoubia et, tout près, la Médersa Ben Youssef.", "Ben Youssef is a few steps from the Koutoubia.",
    "Ben Youssef está cerca de la Koutoubia.", "Ben Youssef kayna 7da l Koutoubia.", "À deux pas de la Koutoubia, Ben Youssef vous attend.",
    "Die Médersa Ben Youssef liegt direkt neben der Koutoubia.", "Ben Youssef è a due passi dalla Koutoubia.", "Ben Youssef fica perto da Koutoubia.", "Ben Youssef ligt vlak naast de Koutoubia.",
  ]) assert.equal(left(s), "", s);
  assert.equal(left("Ben Youssef est tout près.", "je suis à la Koutoubia"), "", "next to what they named");
});

test("what is true, denied or unknown stays", () => {
  for (const s of [
    "La Koutoubia est à deux pas de la place Jemaa el-Fna.", "Ben Youssef n'est pas à côté de la Koutoubia.", "La Koutoubia et la Médersa Ben Youssef sont superbes.",
    "Ben Youssef liegt nicht in der Nähe der Koutoubia.", "La Koutoubia è vicino alla Place Jemaa el-Fna.", "Le Palais El Badi est à côté de la Koutoubia.", "La Koutoubia est dans la médina, à côté des jardins. Ben Youssef est au nord.", "Bab Boujloud est à Fès, près de la Koutoubia des Fassis.",
    "Après Ben Youssef, voyez la Koutoubia, tout près de la place Jemaa el-Fna.",
  ]) assert.equal(left(s), s);
});
