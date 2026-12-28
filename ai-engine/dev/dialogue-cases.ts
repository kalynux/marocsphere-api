import type { Desire } from "../src/brain/brain.ts";

/** Never used for training, like the exam. */
export interface Turn {
  say: string;
  language: Desire["language"];
  city?: string;
  /** What the French restatement must hold: the proof that it was understood. */
  means: RegExp;
}
const t = (say: string, language: Desire["language"], means: RegExp, city?: string): Turn => ({ say, language, means, ...(city ? { city } : {}) });

export const DIALOGUES: Turn[][] = [
  [
    t("Bonjour, que voir a Fes en une journee ?", "fr", /F[èe]s/, "Fès"),
    t("KIF DAIRA MRRAKESH F LBERD", "darija", /froid|hiver/i, "Marrakech"),
    t("BGHITEK TWERINI FIN NMCHI ANA O SAHBTI BLIL ? POUR SOIR22 ZWINA", "darija", /soir|nuit/i, "Marrakech"),
    t("HAD L3CHIA WACH KAINA CHI HAFLA WLA BRNAMAJ WWZININ", "darija", /f[êe]te|soir[ée]e|concert/i, "Marrakech"),
    t("JE VEUX QUE TU LE DIRIGE DANS LES ANCIENNES MEDINA A MARRAKECH POUR FAIRE LE CHANGE DE MES EUROS", "fr", /euros|change/i, "Marrakech"),
  ],
  // Words that the instructions do not explain: they show whether it reads darija, or only the list.
  [
    t("salam khouya, 3afak chno mzyan ndir f chefchaouen m3a lwalida, rah kat3ya bzzaf", "darija", /fatigu/i, "Chefchaouen"),
    t("w ila tahet chta?", "darija", /pluie|pleu|pluv/i, "Chefchaouen"),
    t("safi, daba goul liya 3la rbat, wach tatste7e9 tzar?", "darija", /m[ée]rite|vaut/i, "Rabat"),
  ],
  [t("ma 3ndich lflous bzaf, wach nqder ntsara f fes b 200 dh", "darija", /promen|balad|visit/i, "Fès")],
  [t("واش كاين شي حاجة نديرو مع الدراري فمراكش الصباح", "darija", /enfants/i, "Marrakech")],
  [t("fach kaykon lmosm dyal lward?", "darija", /rose/i)],
  [t("tla9it m3a wa7ed lguide w ma3jebnich, 3tini chi wa7ed akhor f fes", "darija", /autre/i, "Fès")],
];
