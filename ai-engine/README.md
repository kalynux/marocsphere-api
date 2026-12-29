# La Boussole: the AI engine

A separate service that answers the API's assistant webhook ([contract](../docs/n8n/N8N-CONTRACT.md)).
The model understands and tells; the code checks and decides. It has no database, and reads only the API's public lists.

| Step | Where |
|---|---|
| A1, read the real wish | `src/brain/` (model) |
| A4, keep only what is verified | `src/agents/authentic.ts` |
| A2 + A5, trace and tell the quest | `src/brain/` (model) |
| A3, make each day feasible | `src/agents/optimise.ts` |

## Run it on a laptop

Node 24 or later; no Java, Docker or MongoDB. A stand-in for the API holds the seed's data (`dev/mock-api.ts`).

```bash
npm install
npm run dev                                          # offline: word rules, no model, no key
npm run chat -- "5 jours calmes depuis Marrakech"    # in a second terminal
npm run check                                        # types and tests
npm run barriers                                     # removes each barrier in a copy: a test must fail (30 s)
npm run exam                                         # 100 invented requests to the model of .env, marked by rules (1 min)
npm run exam -- fatima                               # her character, frankness and protection, and real questions; read the answers
```

With the real model: `BRAIN=claude npm run dev`, after `ant auth login   # or set ANTHROPIC_API_KEY, ant CLI: https://platform.claude.com/docs/en/cli-sdks-libraries/cli/quickstart`.

With an open model on this computer: start its server (llama.cpp, Ollama, LM Studio or vLLM) at `LOCAL_LLM_URL`, then
`BRAIN=local npm run dev`. The code's checks are the same for every model.

With Qwen hosted by Alibaba Cloud: put `BRAIN=alibaba`, `ALIBABA_LLM_URL` and `ALIBABA_API_KEY` in `.env`, then `npm run dev`. `LLM_BACKUP_MODEL` names a second model, asked when the first is down or its quota is used up.
The key belongs to one region and one workspace. The travellers' messages then leave for Alibaba: invented ones only, for now.

`npm run import:traditions -- "<folder>"` turns the collected `morocco_data*.csv` files into `data/traditions.json`, which stays
out of git: its texts come from other sites. The engine picks up to four entries that fit the wish, and cites those it uses.

## What is known besides the catalogue (D-206)

`src/knowledge/practical.ts`: roads, trains, taxis, money, papers, weather, desert, mosques, Ramadan, law, safety. The model picks the
subjects, the code gives it the lines, and it may quote only their figures. Temperatures are the means 1991-2020 of the Moroccan weather
service (worldweather.wmo.int); `osm/roads.json` was worked out on OpenStreetMap's roads (ODbL). A line without a source is common
knowledge nobody confirmed yet. `npm run exam -- all` asks 55 questions of 22 families, plus Fatima's. Read them again before each season.

## Fatima (D-205)

`src/agents/protection.ts` holds the texts for a traveller in trouble and the emergency numbers: they are Morocco's own (protectioncivile.ma,
the French embassy in Rabat). Read them again before each season. `src/agents/persona.ts` removes what would give her a past. Her character is in `src/brain/prompts.ts`.

## Carry on the work

`TASKS.md` is the ordered list. In Claude Code, opened in this folder, `/next-task` does the next one; `/next-task statut` only reports.

## Plug it into the API

`.env.example` lists the engine's settings. In the API: `AI_PROVIDER=n8n`, `AI_ASSISTANT_WEBHOOK_URL=<engine>/webhook/assistant`,
`AI_PRICING_WEBHOOK_URL=<engine>/webhook/pricing`, the same `AI_WEBHOOK_SECRET`, `AI_HEALTH_URL=<engine>/healthz`.

The engine writes at most `MAX_ACTIVE_ANSWERS` answers at the same time (8). The next request gets `503` before any call to the
model, and the API tells the traveller to try again.

Each answer leaves one line in the log, a failed one too: its tokens and its cost in dollars, never a text. The prices are in
`src/brain/meter.ts`. After a refusal, an attempt that was not billed is counted too: the cost is then an upper estimate. A call
stopped by the deadline has no count.

"Change day 2" works from `lastItinerary`, the last trip draft, which the API sends (D-203).

## Not done yet

- Never tried with a real model, Claude or local, nor with the real API.
- Price predictions answer `501`: the dashboard shows them as unavailable.
- An unverified name in free text is removed when the model declares it, or when it reads as a place ("Riad X", "X Restaurant").
  A bare name the model does not declare ("La Mamounia"), or one in Arabic script, still passes.
- Slots are not read: experiences and tours are proposed "to be booked".

## The map (OpenStreetMap)

`src/knowledge/osm/map.json` holds places of Marrakech and Fès (restaurants, hotels, exchange offices, evenings out…), so that the
assistant can answer about what the catalogue does not have. © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors,
under the [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/): this file alone, never mixed with MarocSphere's own data.
`npm run import:map` writes it again; a city is one line of `dev/import-map.ts`. Nobody verified these places: they never enter an
itinerary, and the code adds that and the credit below each reply that names one.

`src/knowledge/overture/places.json` does the same for the other towns, with beds, meals and cafés only, from
[Overture Maps](https://overturemaps.org) (Meta, Microsoft, Foursquare and others; CDLA-Permissive-2.0, Apache-2.0, CC0-1.0). It stays in its
own file, with its own credit. `npm run import:overture -- <file.csv>` writes it again. A place well known online is more sure to exist in
Overture's eyes, so the small ones without a page are missing: this is a first help, not the counter-visibility we are after.
