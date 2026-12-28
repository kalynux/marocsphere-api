import assert from "node:assert/strict";
import { type Mock, type TestContext, test } from "node:test";
import { LISTS } from "../dev/mock-api.ts";
import { Catalog } from "../src/knowledge/catalog.ts";

/** The API's four lists, changed for one test. `calls` keeps the paths asked. */
function api(t: TestContext, change: { landmarks?: unknown[]; pages?: number } = {}) {
  const state = { status: 200, calls: [] as string[] };
  t.mock.method(globalThis, "fetch", async (url: string) => {
    const path = new URL(url).pathname.replace("/api/public/", "");
    state.calls.push(path);
    const data = path === "landmarks" && change.landmarks ? change.landmarks : LISTS[path];
    return Response.json({ data, meta: { pages: path === "landmarks" ? change.pages ?? 1 : 1 } }, { status: state.status });
  });
  t.mock.method(console, "warn", () => {});
  return state;
}
const later = (t: TestContext, ms: number) => {
  (Date.now as Partial<Mock<() => number>>).mock?.restore();
  const at = Date.now() + ms;
  t.mock.method(Date, "now", () => at);
};
const first = LISTS.landmarks![0] as Record<string, unknown>;
const MINUTE = 60_000;

test("an API error is an error, even with a body that reads well", async (t) => {
  api(t).status = 500;
  await assert.rejects(new Catalog("http://api", MINUTE).all(), /answered 500/);
});

test("a malformed entry stops the reading: a price that is not a number is never told", async (t) => {
  api(t, { landmarks: [{ ...first, entryFee: "gratuit" }] });
  await assert.rejects(new Catalog("http://api", MINUTE).all());
});

test("an entry without a name or a city is left out", async (t) => {
  api(t, { landmarks: [first, { ...first, id: "a", name: "" }, { ...first, id: "b", zone: " " }] });
  const landmarks = (await new Catalog("http://api", MINUTE).all()).filter((i) => i.kind === "LANDMARK");
  assert.deepEqual(landmarks.map((i) => i.id), [first.id]);
});

test("simultaneous requests read the lists once, and the copy serves until it is old", async (t) => {
  const state = api(t);
  const catalog = new Catalog("http://api", 5 * MINUTE);
  await Promise.all([catalog.all(), catalog.all(), catalog.all()]);
  await catalog.all();
  assert.equal(state.calls.length, 4);
  later(t, 6 * MINUTE);
  await catalog.all();
  assert.equal(state.calls.length, 8);
});

test("without the API the last copy serves for an hour, not more", async (t) => {
  const state = api(t);
  const catalog = new Catalog("http://api", 5 * MINUTE);
  const items = await catalog.all();
  state.status = 503;
  later(t, 30 * MINUTE);
  assert.equal(await catalog.all(), items);
  later(t, 61 * MINUTE);
  await assert.rejects(catalog.all(), /answered 503/);
});

test("at most ten pages of a list are read", async (t) => {
  const state = api(t, { pages: 15 });
  await new Catalog("http://api", MINUTE).all();
  assert.equal(state.calls.filter((p) => p === "landmarks").length, 10);
});
