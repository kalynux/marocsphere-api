import assert from "node:assert/strict";
import { existsSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { test } from "node:test";
import { AssistantRequest } from "../src/contract.ts";

const PAGE = join(import.meta.dirname, "../../docs/n8n/N8N-CONTRACT.md");

// `npm run barriers` tests copies, which do not hold the API's docs.
test("the API's contract page still shows the request we read and the answer we give", { skip: !existsSync(PAGE) }, () => {
  const assistant = readFileSync(PAGE, "utf8").split("## Assistant")[1]!.split("## Pricing")[0]!;
  const [request, response] = [...assistant.matchAll(/```json\s([\s\S]*?)```/g)].map((m) => JSON.parse(m[1]!));
  const read = AssistantRequest.parse(request);
  // A field the page adds and we do not read shows here.
  assert.deepEqual(read, request);
  assert.deepEqual(Object.keys(response), ["reply", "sources", "intent", "itinerary"]);
  assert.deepEqual(Object.keys(response.itinerary), ["title", "startDate", "notes", "days"]);
  assert.deepEqual(Object.keys(response.itinerary.days[0]), ["city", "note", "stops"]);
  assert.deepEqual(response.itinerary.days[0].stops.map((s: object) => Object.keys(s)), [["kind", "refId", "title", "time"], ["kind", "title", "time"]]);
});
