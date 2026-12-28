/** Same comparison key as the API's `NameKey`: lower case, no accents, letters and digits only. */
export function nameKey(text: string): string {
  return text.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().replace(/[^\p{L}\p{N}]/gu, "");
}

/** The towns that other languages spell otherwise, as `nameKey` gives them. */
const OTHER_SPELLINGS: Record<string, string> = {
  fez: "fes", mequinez: "meknes", marrakesh: "marrakech", marrakesch: "marrakech", marraquexe: "marrakech", marraquech: "marrakech", marrakchi: "marrakech", marrakesj: "marrakech", merrakch: "marrakech", casa: "casablanca", darelbeida: "casablanca",
  tangier: "tanger", tangiers: "tanger", tanja: "tanger", tangeri: "tanger", tangeriers: "tanger", rbat: "rabat", chaouen: "chefchaouen", xauen: "chefchaouen", chefchauen: "chefchaouen",
  uarzazate: "ouarzazate", warzazat: "ouarzazate", esauira: "essaouira", mogador: "essaouira", essauira: "essaouira", tetuan: "tetouan",
};

export function townKey(town: string): string {
  const key = nameKey(town);
  return OTHER_SPELLINGS[key] ?? key;
}

export function cut(text: string, max: number): string {
  return text.length <= max ? text : `${text.slice(0, max - 1).trimEnd()}…`;
}

/** Its sentences and lines, spaces included: joined again they give the same text. */
export const sentences = (text: string): string[] => text.split(/(?<=[.!?؟…])(?=\s)|(?=\n)/);

export function blankToNull(text: string | null | undefined): string | null {
  const t = text?.trim();
  return t ? t : null;
}
