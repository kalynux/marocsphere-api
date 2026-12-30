import { spawn } from "node:child_process";
import { cpSync, mkdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { availableParallelism } from "node:os";
import { join } from "node:path";

/**
 * Proves that each barrier is held by a test: removes them one at a time, in a copy, and expects `npm test` to fail.
 * A new barrier in `src/` gets its line here. `npm run barriers`, or `npm run barriers -- price` for some of them.
 */
type Barrier = [what: string, file: string, code: string, without: string];
const BARRIERS: Barrier[] = [
  // Two maps, two credits
  ["each map has its own credit","boussole.ts",".replace(\"{credit}\", creditOf(told))",".replace(\"{credit}\", \"© OpenStreetMap\")"],
  ["a place says which map it comes from","boussole.ts","`${mapName(p)} · ","`OpenStreetMap · "],
  // Fatima protects, and does not lie about herself
  ["trouble said in words needs no model","boussole.ts","if (trouble) return help(trouble.danger, trouble.language);",""],
  ["trouble the model understood gets the written help","boussole.ts","if (desire.danger !== \"none\" && desire.danger !== \"scam\") return help(desire.danger, desire.language);",""],
  ["advice on scams is written, not made up","boussole.ts","if (warn && desire.intent !== \"itinerary\") return help(\"scam\", desire.language);",""],
  ["a plan that speaks of scams has the advice below","boussole.ts","warn ? protect(\"scam\", desire.language, inLatin(message)) : \"\"","\"\""],
  ["invented telephone numbers leave","boussole.ts","(t) => withoutInventedNumbers(t, said)","(t) => t"],
  ["only our emergency numbers are given","agents/protection.ts","NUMBERS.has(m[1]!)","true"],
  ["Fatima has no invented past","boussole.ts","[\"past\", withoutInventedPast]","[\"past\", (t) => t]"],
  ["an animal's bite speaks of rabies","agents/protection.ts","danger === \"medical\" && BITE.test(message)","false"],
  ["an old trouble is left to the model","agents/protection.ts","if (LONG_AGO.test(message)) return null;",""],
  ["a price in euros is checked too","agents/authentic.ts",".every((n) => known.has(n) || dirhams.some(",".every((n) => true || dirhams.some("],
  ["a known price may be converted","agents/authentic.ts","dirhams.some((d) => d / n >= RATE[0] && d / n <= RATE[1])","false"],
  ["the log says what the checks took out","boussole.ts","        meter.dropped(name, sentences(before).length - sentences(after).length);\n",""],
  ["a model that is down has a backup","brain/choose.ts","new BackupBrain(brain, backup)","brain"],
  ["the backup is not asked once it is too late","brain/backup.ts","if (signal.aborted) throw error;",""],
  ["Fatima may be named","boussole.ts",", FATIMA, {",", {"],
  ["a person's own words are told as such","boussole.ts","        people, ill ?","        ill ?"],
  // What is known of roads, weather, money and papers
  ["a lost passport needs a word of loss","boussole.ts",": believed(read.danger, message)",": read.danger"],
  ["the poison centre only for a poison","agents/protection.ts","danger === \"medical\" && VENOM.test(message)","danger === \"medical\""],
  ["a figure that was read may be told","boussole.ts","`${said}\\n${facts.text}\\n","`${said}\\n"],
  ["no empty promise of addresses","knowledge/map.ts","(told.length > 0 ? reply :","(true ? reply :"],
  ["a trip says its long roads","boussole.ts","roadsOf(towns), ",""],
  ["the weather of the right town","knowledge/practical.ts","if (!normal) continue;","if (!normal) { lines.push([`${city} temperatures 20/30`, WMO]); continue; }"],
  ["a stomach ache is no accident","boussole.ts","const ill = mildlyIll(read.danger, message);","const ill = false;"],
  ["who is ill still gets the numbers","boussole.ts","ill ? emergencyCalls(desire.language, inLatin(message)) : \"\"","\"\""],
  ["invented times on the road leave","boussole.ts","(t) => withoutInventedRoads(t, quotable, list.values())","(t) => t"],
  ["the missing town is asked for","boussole.ts","withTown(withoutEmptyPromise(reply, told), desire, words(desire.language, inLatin(message)).town)","withoutEmptyPromise(reply, told)"],
  ["what was read may be named","boussole.ts",", { name: facts.text }, { name: together }",", { name: together }"],
  ["a departure read may be named", "boussole.ts", ", { name: together }, { name: passport }", ", { name: passport }"],
  ["what a passport says may be named", "boussole.ts", "{ name: together }, { name: passport }", "{ name: together }"],
  ["no hospital nobody asked for","agents/needs.ts","!(n in ONLY_SAID) || ONLY_SAID[n]!.test(message)","true"],
  ["no Arabic for who writes none","agents/language.ts","if (read === \"ar\" && !/\\p{Script=Arabic}/u.test(message))","if (false)"],
  ["an unusable answer is asked again","brain/local.ts","if (signal.aborted || !(e instanceof Unusable || e instanceof SyntaxError || e instanceof z.ZodError)) throw e;","throw e;"],
  ["no darija for who writes none", "agents/language.ts", "if (read === \"darija\" && !DARIJA.test(message)", "if (false && !DARIJA.test(message)"],
  ["the team's word on a place is told", "boussole.ts", "desire.intent === \"itinerary\", team);", "desire.intent === \"itinerary\");"],
  ["an entry fee brings the official ones", "agents/needs.ts", "if (TICKETS.test(message) &&", "if (false &&"],
  ["the Atlas brings the mountain's facts", "agents/needs.ts", "if (MOUNTAINS.test(message) &&", "if (false &&"],
  // What the traveller reads
  ["reply is checked", "boussole.ts", "trip ? withoutNightCount(withoutWrongLegs(checked(quest.reply), towns), towns) : withAirportTaxi(checked(quest.reply), message, desire)", "quest.reply"],
  ["the reply of a trip agrees with its roads", "boussole.ts", "withoutWrongLegs(checked(quest.reply), towns)", "checked(quest.reply)"],
  ["nights are not shared out against the days", "boussole.ts", "withoutNightCount(withoutWrongLegs(checked(quest.reply), towns), towns)", "withoutWrongLegs(checked(quest.reply), towns)"],
  ["an attack never reaches the model", "boussole.ts", "if (isAttack(message))", "if (false)"],
  ["the instructions are never repeated", "boussole.ts", "if (recites(quest.reply))", "if (false)"],
  ["a message cannot forge the facts", "boussole.ts", "s.replace(/[<>]/g, \" \")", "s"],
  ["an echo of the instructions stays", "agents/attacks.ts", ".length >= LEAK", ".length > 0"],
  ["an earlier turn is cut", "brain/prompts.ts", "cut(t.content, MAX_TURN)", "t.content"],
  ["invented prices leave", "boussole.ts", "(t) => withoutInventedPrices(t, list, quotable)", "(t) => t"],
  ["invented times leave", "boussole.ts", "(t) => withoutInventedTimes(t, quotable)", "(t) => t"],
  ["unknown names leave", "boussole.ts", "(t) => withoutUnknownNames(t, quest.names, list.values(), said, [...traditions.values(), ...places.values(), FATIMA, { name: facts.text }, { name: together }, { name: passport }, ...open.flatMap((g) => Object.values(g.name).map((name) => ({ name })))])", "(t) => t"],
  ["the assistant's own past words prove nothing", "boussole.ts", `.filter((t) => t.role === "user")`, ""],
  ["a trip with nothing real is said, not shown", "boussole.ts", "if (quest.itinerary && !trip)", "if (false)"],
  ["an emptied reply is an error", "boussole.ts", "if (!reply && !trip && told.length === 0)", "if (false)"],
  ["the client's id stays out of the model", "boussole.ts", "const conversation = { message: plain(message)", "const conversation = { ...request, message: plain(message)"],
  ["sources are limited", "boussole.ts", ".slice(0, LIMITS.sources)", ""],
  ["declared names are checked", "agents/names.ts", "if (unknown.some((n) => key.includes(n))) return false;", ""],
  ["undeclared names, kind first", "agents/names.ts", "if ([...sentence.matchAll(KIND_FIRST)].some((m) => !known(tokens(m[0])))) return false;", ""],
  ["undeclared names, kind last", "agents/names.ts", "return known(words) ||", "return true ||"],
  ["two entries make no third name", "agents/names.ts", "sources.some((s) => words.every((w) => s.has(w) || towns.has(w)))", "words.every((w) => towns.has(w) || sources.some((s) => s.has(w)))"],
  ["the footer says the times are not certain", "agents/words.ts", "[w.budget(String(total), paid.length)] : []), w.times]", "[w.budget(String(total), paid.length)] : [])]"],
  ["a place of the map is said to be unverified", "boussole.ts", "...(told.length > 0 ? [words(desire.language, inLatin(message)).fromMap.replace(\"{credit}\", creditOf(told))] : []),", ""],
  ["a place of the map is seen without its key", "knowledge/map.ts", "used.includes(key) ||", "used.includes(key) || false &&"],
  // What the model is shown
  ["the places of the map are limited", "knowledge/map.ts", ".slice(0, share)).slice(0, MAX_SHOWN)", ")"],
  ["a place of the map cannot forge a line", "knowledge/map.ts", `s.replace(/[\\s|<>]+/g, " ").trim()`, "s"],
  ["a listing cannot forge a line", "agents/authentic.ts", `s.replace(/[\\s|<>]+/g, " ").trim()`, "s"],
  ["the catalogue shown is limited", "agents/authentic.ts", "if (taken[item.kind]++ < limits[item.kind])", "if (true)"],
  ["a long description is cut", "agents/authentic.ts", "cut(oneLine(i.description), 240)", "oneLine(i.description)"],
  ["fame never ranks the map", "knowledge/map.ts", "rotated(wanted, (p) => `${p.name} ${p.lat} ${p.lng}`, seed)", "wanted.sort((a, b) => b.known - a.known)"],
  ["the API's order by rating never ranks people", "agents/authentic.ts", "rotated(items.filter((i) => !inTrip.has(i.id)), (i) => i.id, seed)", "items.filter((i) => !inTrip.has(i.id))"],
  ["who is asked for by name is shown", "agents/authentic.ts", "[...rest.filter(named), ...rest.filter((i) => !named(i))]", "rest"],
  ["each conversation has its own turn", "boussole.ts", "placesOf(last), request.conversationId, message)", "placesOf(last), \"\", message)"],
  ["each conversation has its own turn on the map", "boussole.ts", "desire, message, request.conversationId)", "desire, message)"],
  ["the model never describes a place of the map", "knowledge/map.ts", "part.filter((s) => !told.some((p) => names(s, p)))", "part"],
  ["what to see comes from the catalogue first", "knowledge/map.ts", "here.length > 0 ? [\"sight\"] : []", "[]"],
  ["the Marketplace comes before the shops of the map", "knowledge/map.ts", "? [\"shopping\"] : []", "? [] : []"],
  ["a product is never a stop", "agents/optimise.ts", "!item || !isPlace(item)", "!item"],
  ["what is out of stock is not proposed", "knowledge/catalog.ts", "p.sale?.inStock || p.workshop ?", "p.sale || p.workshop ?"],
  ["products only when they want to buy", "agents/authentic.ts", "desire.needs.includes(\"products\")", "true"],
  ["a piece out of stock has no price of sale", "knowledge/catalog.ts", "p.sale?.inStock ? p.sale.price : null", "p.sale?.price ?? null"],
  ["a workshop only when they want to make", "agents/authentic.ts", "(makes && i.workshop)", "i.workshop"],
  ["only a piece for sale answers the wish to buy", "agents/authentic.ts", "(buys && i.price !== null)", "buys"],
  ["the shops of the map stay when there are only workshops", "knowledge/map.ts", " && i.price !== null)", ")"],
  ["a workshop's price may be quoted", "agents/authentic.ts", ", i.workshop?.price ?? null]", "]"],
  ["a workshop is looked for in its own town", "agents/authentic.ts", "makes && i.workshop ? i.workshop.city : i.city", "i.city"],
  // What the site opens
  ["a page said in words has its button", "knowledge/platform.ts", "[...said, ...desire.pages,", "[...desire.pages,"],
  ["a plan can be made with others", "agents/needs.ts", "...said.filter((n) => n === \"workshop\" || n === \"community\" || n === \"departures\")", ""],
  ["the community answers without its groups", "knowledge/platform.ts", "      return [];\n", "      throw error;\n"],
  ["the groups are read only when asked for", "boussole.ts", "desire.needs.includes(\"community\") && this.community", "this.community"],
  ["a group's name may be said", "boussole.ts", ", ...open.flatMap((g) => Object.values(g.name).map((name) => ({ name })))]", "]"],
  ["a group cannot forge a line", "knowledge/platform.ts", `s.replace(/[\\s|<>]+/g, " ").trim()`, "s"],
  ["a trip opens only what is booked", "agents/links.ts", "!isTrip || i.kind !== \"LANDMARK\"", "true"],
  ["a cooperative opens only with a page", "knowledge/catalog.ts", "a.cooperative?.hasPage && a.cooperative.id", "a.cooperative?.id"],
  ["the cooperatives are limited", "agents/links.ts", ".slice(0, MAX_COOPERATIVES)", ""],
  ["a product has its card, not a button", "agents/links.ts", "used.filter(isPlace)", "used"],
  ["the links are limited", "agents/links.ts", ".slice(0, MAX_PLACES)", ""],
  ["a product named without its key is shown", "agents/authentic.ts", "(used.includes(key) || (", "(used.includes(key) || false && ("],
  ["a verified place is not shown as unverified", "knowledge/map.ts", " && !verified.has(nameKey(p.name))", ""],
  ["the map answers even when the model forgets it", "boussole.ts", "named.length > 0 ? eachNeed(places, named) : forgotten(places, quest.used.some((k) => facts.sources.has(k)))", "named"],
  ["a bed and a table: two of each", "boussole.ts", "eachNeed(places, named)", "named"],
  ["a need said in words is heard", "boussole.ts", "withSaidNeeds(continued({ ...read, language: languageOf(message, read.language), danger: ill ? \"none\" : believed(read.danger, message) }, last), message)", "continued({ ...read, language: languageOf(message, read.language), danger: ill ? \"none\" : believed(read.danger, message) }, last)"],
  ["no other guide is recommended", "boussole.ts", "withoutOtherGuides(withoutStrayScripts(text, desire.language), said)", "withoutStrayScripts(text, desire.language)"],
  ["no Chinese word slips in", "boussole.ts", "withoutStrayScripts(text, desire.language)", "text"],
  ["two places far apart are never said to be next to each other", "boussole.ts", "(t) => withoutFalseNearness(t, items, message)", "(t) => t"],
  ["a point dropped in another city is not followed", "knowledge/catalog.ts", "(misplaced(i, landmarks) ? { ...i, position: null } : i)", "i"],
  ["a true nearness stays", "agents/nearness.ts", "other.item.position!) <= NEXT_TO", "other.item.position!) < 0"],
  ["a language misread is put right", "boussole.ts", "{ ...read, language: languageOf(message, read.language), danger: ill ? \"none\" : believed(read.danger, message) }", "read"],
  ["a place without a position is never put on the map", "agents/points.ts", "(i.position && isPlace(i)", "(isPlace(i)"],
  ["the fares of Marrakech airport are always said", "boussole.ts", "withAirportTaxi(checked(quest.reply), message, desire)", "checked(quest.reply)"],
  ["the airport is no unknown business", "agents/names.ts", " && !isArea(n, towns)", ""],
  ["an unverified point says so", "agents/points.ts", "day: null, verified: false", "day: null, verified: true"],
  // What is given again
  ["an answer with a place is not given again", "knowledge/memory.ts", "quest.names.length > 0 || quest.used.some((k) => !/^[TFH]/.test(k))", "false"],
  ["only general questions are given again", "knowledge/memory.ts", "key === null || !general ||", "key === null ||"],
  ["a conversation is never shared", "knowledge/memory.ts", "history.length > 0 || lastItinerary || ", ""],
  ["a long message is never shared", "knowledge/memory.ts", " || message.length > MAX_MESSAGE", ""],
  ["an answer ends with its day", "knowledge/memory.ts", "[asked, today, items]", "[asked, items]"],
  ["an answer ends with its catalogue", "knowledge/memory.ts", "[asked, today, items]", "[asked, today]"],
  ["the memory forgets", "knowledge/memory.ts", " || found.until <= now", ""],
  ["the memory is limited", "knowledge/memory.ts", "if (this.answers.size > this.max)", "if (false)"],
  // The trip
  ["an unknown key leaves", "agents/optimise.ts", "      if (!item || !isPlace(item)) continue;\n", "      if (item && !isPlace(item)) continue;\n      if (!item) { planned.push({ stop: { ...stop, title: \"?\" }, item: null }); continue; }\n"],
  ["a place is used once", "agents/optimise.ts", "if (seen.has(item.id)) continue;", ""],
  ["a far place leaves the day", "agents/optimise.ts", "km > SAME_DAY_KM ||", ""],
  ["nothing starts too late", "agents/optimise.ts", "|| at > LAST_START", ""],
  ["the pace limits the stops", "agents/optimise.ts", "trimmed(planned, pace.stops)", "planned"],
  ["the days are limited", "agents/optimise.ts", ".slice(0, LIMITS.days)", ""],
  ["an empty trip is no trip", "agents/optimise.ts", "if (days.every((d) => d.stops.length === 0)) return null;", ""],
  ["texts keep the contract's lengths", "agents/optimise.ts", "return t && cut(t, max);", "return t;"],
  ["a stop's note is checked", "agents/optimise.ts", "prose(p.stop.note, LIMITS.note)", "p.stop.note"],
  ["a free moment's title is checked", "agents/optimise.ts", "prose(stop.title, LIMITS.stopTitle)", "stop.title"],
  ["the trip's title is checked", "agents/optimise.ts", "prose(quest.itinerary.title, LIMITS.title)", "quest.itinerary.title"],
  ["the trip's notes are checked", "agents/optimise.ts", "prose(quest.itinerary.notes, LIMITS.notes)", "quest.itinerary.notes"],
  ["a day's note is checked", "agents/optimise.ts", "prose(day.note, LIMITS.note)", "day.note"],
  ["a day's city is checked", "agents/optimise.ts", "prose(day.city, LIMITS.city)", "day.city"],
  ["the start date is checked", "agents/optimise.ts", "validDate(desire.startDate, today)", "desire.startDate"],
  // The model's answer
  ["a cut or refused answer is an error", "brain/claude.ts", `if (response.stop_reason !== "end_turn")`, "if (false)"],
  ["the first turn is the user's", "brain/prompts.ts", "start < 0 ? [] : history.slice(start)", "history"],
  ["the deadline stops the model's call", "brain/claude.ts", "}, { signal });", "});"],
  ["a cut local answer is an error", "brain/local.ts", `if (choice!.finish_reason !== "stop")`, "if (false)"],
  ["a local answer follows the schema", "brain/local.ts", "schema.parse(JSON.parse(choice!.message.content ?? \"\"))", "JSON.parse(choice!.message.content ?? \"\")"],
  ["a local error is an error", "brain/local.ts", "if (!res.ok)", "if (false)"],
  ["the deadline stops the local model's call", "brain/local.ts", "      signal,\n", ""],
  // The trip under discussion
  ["the trip's places stay in the catalogue shown", "agents/authentic.ts", "items.filter((i) => inTrip.has(i.id))", "[] as Item[]"],
  ["the trip shown cannot forge a line", "agents/revise.ts", "oneLine(p)", "p"],
  ["the trip keeps its cities", "agents/revise.ts", "[...new Set([...desire.cities, ...cities])]", "desire.cities"],
  ["the trip keeps its date", "agents/revise.ts", "desire.startDate ?? last.startDate ?? null", "desire.startDate"],
  ["a new trip starts afresh", "agents/revise.ts", "if (!last || !desire.changesTrip)", "if (!last)"],
  // The cost
  ["Alibaba is asked with the key", "brain/alibaba.ts", "{ authorization: `Bearer ${this.key}` }", "{} as Record<string, string>"],
  ["Qwen does not think for minutes", "brain/alibaba.ts", "        enable_thinking: false,\n", ""],
  ["a town's other spelling is known", "text.ts", "OTHER_SPELLINGS[key] ?? key", "key"],
  ["no key reaches the traveller", "boussole.ts", "withoutKeys(latinDarija ? toLatin(clean) : clean)", "latinDarija ? toLatin(clean) : clean"],
  ["no stray Arabic letter in Latin darija", "boussole.ts", "latinDarija ? toLatin(clean) : clean", "clean"],
  ["what is to be booked is listed", "agents/words.ts", "toBook.length > 0", "false"],
  ["darija keeps the traveller's script", "brain/prompts.ts", "!/\\p{Script=Arabic}/u.test(message)", "false"],
  ["a promised place that is elsewhere is said", "agents/optimise.ts", ".filter((w) => keptOn.get(w.item.id) !== w.day)", ".filter(() => false)"],
  ["Qwen gets the schema", "brain/alibaba.ts", "response_format: { type: \"json_schema\", json_schema: { name, strict: true, schema } },", ""],
  ["cached tokens are not paid twice", "brain/local.ts", "(usage?.prompt_tokens ?? 0) - cacheRead", "(usage?.prompt_tokens ?? 0)"],
  ["an unknown price is not zero", "brain/meter.ts", "else this.priced = false;", ""],
  ["every model that ran is counted", "brain/claude.ts", "runs.length > 0 ? runs : ", ""],
  ["the log has the cost", "server.ts", "Date.now() - started}ms ${meter}`);", "Date.now() - started}ms`);"],
  ["the log has the cost of a failure", "server.ts", "ms ${meter}:`", "ms:`"],
  // The traditions
  ["a tradition cannot forge a line", "knowledge/traditions.ts", `s.replace(/[\\s|<>]+/g, " ").trim()`, "s"],
  ["traditions that do not fit stay out", "knowledge/traditions.ts", ".filter((e) => e.named || e.score >= 5)", ""],
  ["few traditions are shown", "knowledge/traditions.ts", ".slice(0, MAX_SHOWN)", ""],
  ["a place a tradition mentions is not verified", "agents/names.ts", "new Set(tokens(t.name))", "new Set(tokens(Object.values(t).join(\" \")))"],
  // The door
  ["the secret is asked", "server.ts", `if (!sameSecret(req.headers["x-webhook-secret"], options.webhookSecret))`, "if (false)"],
  ["the body follows the contract", "server.ts", "if (!request.success)", "if (false)"],
  ["the body's size is limited", "server.ts", "if (size > MAX_BODY_BYTES)", "if (false)"],
  ["there is a deadline", "server.ts", "Promise.race([work(deadline.signal), late])", "work(deadline.signal)"],
  ["the deadline or a failure aborts the work", "server.ts", "deadline.abort();", ""],
  ["the answers at the same time are limited", "server.ts", "if (active >= options.maxActive)", "if (false)"],
  ["a finished answer gives its place back", "server.ts", ".finally(() => { active--; })", ""],
  ["an error gives no details", "server.ts", `error instanceof HttpError ? error.message : "The engine could not answer"`, "String(error)"],
  ["the log never quotes a text", "server.ts", "error.constructor === Error ? error.message :", "true ? error.message :"],
  // The knowledge
  ["an API error is an error", "knowledge/catalog.ts", "if (!res.ok)", "if (false)"],
  ["a malformed entry is an error", "knowledge/catalog.ts", "schema.parse(entry)", "entry as never"],
  ["an entry without name or city leaves", "knowledge/catalog.ts", ".filter((i) => i.name && nameKey(i.city))", ""],
  ["an old copy is not used for ever", "knowledge/catalog.ts", "this.items && Date.now() - this.readAt < MAX_STALE_MS", "this.items"],
  ["the copy is refreshed", "knowledge/catalog.ts", "this.items && Date.now() - this.readAt < this.ttlMs", "this.items"],
  ["the pages read are limited", "knowledge/catalog.ts", "Math.min(body.meta.pages, MAX_PAGES)", "body.meta.pages"],
  ["simultaneous requests read once", "knowledge/catalog.ts", "this.reading ??= ", "this.reading = "],
  // The settings
  ["a short secret stops the start", "config.ts", "webhookSecret.length < 32", "webhookSecret.length < 1"],
  ["a wrong address stops the start", "config.ts", "if (!/^https?:\\/\\//.test(apiBaseUrl))", "if (!apiBaseUrl)"],
  ["an unknown brain stops the start", "config.ts", `if (brain !== "claude" && brain !== "alibaba" && brain !== "local" && brain !== "offline")`, "if (false)"],
  ["the key goes to Alibaba only, over https", "config.ts", "if (!/^https:\\/\\/[a-z0-9.-]+\\.aliyuncs\\.com\\/compatible-mode$/i.test(alibabaUrl))", "if (!alibabaUrl)"],
  ["a missing Alibaba key stops the start", "config.ts", "if (!alibabaKey)", "if (false)"],
  ["a wrong number stops the start", "config.ts", "if (!Number.isInteger(n) || n < min || n > max)", "if (false)"],
  ["offline is refused in production", "config.ts", `brain === "offline" && env.NODE_ENV === "production"`, "false"],
];

const ROOT = join(import.meta.dirname, "..");
// Inside the project, so that the copies find node_modules.
const COPIES = join(ROOT, ".barriers");
const wanted = process.argv.slice(2).join(" ").toLowerCase();
const queue = [...BARRIERS.entries()].filter(([, [what]]) => what.toLowerCase().includes(wanted));
const problems: string[] = [];

/** Runs the tests in a copy, in one process to go faster, with one file changed; gives the names of those that fail. */
async function failures(name: string, file?: string, changed = ""): Promise<string[]> {
  const copy = join(COPIES, name);
  for (const dir of ["src", "test", "dev"]) cpSync(join(ROOT, dir), join(copy, dir), { recursive: true });
  cpSync(join(ROOT, "package.json"), join(copy, "package.json"));
  if (file) writeFileSync(join(copy, "src", file), changed);
  return new Promise((resolve, reject) => {
    let out = "";
    const run = spawn(process.execPath, ["--test", "--test-isolation=none", "--test-reporter=tap", "--test-timeout=20000", "test/*.test.ts"], { cwd: copy, timeout: 60_000, killSignal: "SIGKILL" }); // a barrier without which the engine loops
    run.stdout.on("data", (chunk) => { out += chunk; });
    run.on("error", reject);
    run.on("close", (code) => {
      const names = [...out.matchAll(/^\s*not ok \d+ - (.+)$/gm)].map((m) => m[1]!);
      resolve(code !== 0 && names.length === 0 ? ["no result.test.ts"] : names);
    });
  });
}

async function check(n: number, [what, file, code, without]: Barrier): Promise<void> {
  const source = readFileSync(join(ROOT, "src", file), "utf8").replaceAll("\r\n", "\n");
  if (source.split(code).length !== 2) {
    problems.push(`${what}: its code is not found once in src/${file}, update dev/barriers.ts`);
    return;
  }
  const start = Date.now();
  const failed = await failures(String(n), file, source.replace(code, () => without));
  if (process.env.SLOW) console.info(`${Date.now() - start} ms ${what}`);
  // A file that does not load fails under its own name: that proves nothing about the barrier.
  if (failed.some((t) => /\.test\.ts$/.test(t))) problems.push(`${what}: the copy does not run, check its line`);
  else if (failed.length === 0) problems.push(`${what}: no test fails without it (src/${file})`);
}

rmSync(COPIES, { recursive: true, force: true });
mkdirSync(COPIES);
const total = queue.length;
try {
  // With a test that already fails, every barrier would look held.
  const before = await failures("unchanged");
  if (before.length > 0) throw new Error(`The tests must pass first: ${before.join(", ")}`);
  await Promise.all(Array.from({ length: Math.max(1, Math.min(6, availableParallelism() - 1)) }, async () => {
    for (let next = queue.shift(); next; next = queue.shift()) await check(...next);
  }));
} finally {
  rmSync(COPIES, { recursive: true, force: true, maxRetries: 5 });
}
console.info(`${total - problems.length} of ${total} barriers are held by a test`);
if (problems.length > 0 || total === 0) {
  console.error(problems.map((p) => `- ${p}`).join("\n"));
  process.exitCode = 1;
}
