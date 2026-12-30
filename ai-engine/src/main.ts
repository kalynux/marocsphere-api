import type { AddressInfo } from "node:net";
import { Boussole } from "./boussole.ts";
import { brainOf } from "./brain/choose.ts";
import { readConfig } from "./config.ts";
import { Catalog } from "./knowledge/catalog.ts";
import { readPlaces } from "./knowledge/map.ts";
import { Community } from "./knowledge/platform.ts";
import { PublicTogether } from "./knowledge/together.ts";
import { readTraditions } from "./knowledge/traditions.ts";
import { createEngineServer } from "./server.ts";

const config = readConfig(process.env);
const brain = brainOf(config);
const traditions = readTraditions(config.traditionsFile);
const map = readPlaces();
const boussole = new Boussole(brain, new Catalog(config.apiBaseUrl, config.catalogTtlMs), traditions, undefined, map, new Community(config.apiBaseUrl), new PublicTogether(config.apiBaseUrl));
const server = createEngineServer(boussole, config);
server.listen(config.port, config.host, () => {
  console.info(`La Boussole listens on http://${config.host}:${(server.address() as AddressInfo).port} (brain: ${brain.name}, traditions: ${traditions.length}, map: ${map.length})`);
});
for (const signal of ["SIGINT", "SIGTERM"] as const) process.on(signal, () => server.close(() => process.exit(0)));
