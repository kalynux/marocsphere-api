import assert from "node:assert/strict";
import { type Mock, type TestContext, test } from "node:test";
import { LISTS } from "../dev/mock-api.ts";
import { Catalog } from "../src/knowledge/catalog.ts";

/** The API's five lists, changed for one test. `calls` keeps the paths asked. */
function api(t: TestContext, change: { landmarks?: unknown[]; artisans?: unknown[]; pages?: number } = {}) {
  const state = { status: 200, calls: [] as string[] };
  t.mock.method(globalThis, "fetch", async (url: string) => {
    const path = new URL(url).pathname.replace("/api/public/", "");
    state.calls.push(path);
    const data = change[path as "landmarks" | "artisans"] ?? LISTS[path];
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

test("an artisan and what they make know the cooperative, when it has a page", async (t) => {
  const product = LISTS.products![0] as { artisan: { id: string } };
  const artisan = { ...(LISTS.artisans![0] as object), id: product.artisan.id };
  const of = async (cooperative: object) => {
    api(t, { artisans: [{ ...artisan, cooperative }] });
    const items = await new Catalog("http://api", MINUTE).all();
    t.mock.restoreAll();
    return [items.find((i) => i.kind === "ARTISAN")?.cooperative, items.find((i) => i.madeBy === product.artisan.id)?.cooperative];
  };
  assert.deepEqual(await of({ id: "c-1", name: "Safi", hasPage: true }), ["c-1", "c-1"]);
  assert.deepEqual(await of({ id: "c-1", name: "Safi", hasPage: false }), [undefined, undefined]);
});

test("simultaneous requests read the lists once, and the copy serves until it is old", async (t) => {
  const state = api(t);
  const catalog = new Catalog("http://api", 5 * MINUTE);
  await Promise.all([catalog.all(), catalog.all(), catalog.all()]);
  await catalog.all();
  assert.equal(state.calls.length, 5);
  later(t, 6 * MINUTE);
  await catalog.all();
  assert.equal(state.calls.length, 10);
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

test("a partner has a point only when the API shows one", async (t) => {
  api(t);
  const items = await new Catalog("http://api", MINUTE).all();
  const at = (kind: string) => items.filter((i) => i.kind === kind).map((i) => i.position);
  assert.deepEqual(at("ARTISAN"), [null, { lat: 34.066, lng: -4.9716 }, null]);
  assert.deepEqual(at("GUIDE"), [{ lat: 31.6258, lng: -7.9891 }, null]);
  assert.deepEqual(at("EXPERIENCE"), [null, null, null], "its meeting point is only text: never guessed from its guide's");
});

test("a point dropped far from the partner's own city is not followed", async (t) => {
  const leather = LISTS.artisans![1] as Record<string, unknown>;
  const { visitPoint: _, ...older } = leather;
  api(t, { artisans: [
    { ...leather, visitPoint: { latitude: 31.63, longitude: -7.99 } },
    { ...leather, visitPoint: { latitude: 33.8, longitude: -4.98 } },
    { ...leather, city: "Village sans lieu", visitPoint: { latitude: 31.63, longitude: -7.99 } },
    older,
  ] });
  const artisans = (await new Catalog("http://api", MINUTE).all()).filter((i) => i.kind === "ARTISAN");
  assert.deepEqual(artisans.map((i) => i.position !== null), [false, true, true, false]);
});

test("at most ten pages of a list are read", async (t) => {
  const state = api(t, { pages: 15 });
  await new Catalog("http://api", MINUTE).all();
  assert.equal(state.calls.filter((p) => p === "landmarks").length, 10);
});
