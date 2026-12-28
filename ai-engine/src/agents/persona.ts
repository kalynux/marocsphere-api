import { sentences } from "../text.ts";

/** Who speaks: known by name, so that "I am Fatima" is not taken for a person nobody verified. */
export const FATIMA = { name: "Fatima La Boussole MarocSphere فاطمة" };

const own = (body: string) => new RegExp(`(?<![\\p{L}])(?:${body})(?![\\p{L}])`, "iu");
/**
 * Fatima is a character: she has values, not a past. A childhood, a husband or a kitchen of her own would be a lie told to someone
 * who trusts her, and so would saying that she is a person.
 */
const PAST = [
  own("quand j['’]étais (?:petite|jeune|enfant|une? \\p{L}+)|dans ma jeunesse|mon (?:défunt )?mari|mes petits-enfants|ma (?:propre )?(?:mère|grand-mère|fille|cuisine|maison|jeunesse)|j['’]ai grandi|je suis (?:une )?(?:vraie personne|humaine|être humain)"),
  own("when i was (?:a (?:little )?(?:girl|child)|young|little|small)|in my youth|my (?:own |late )?(?:husband|grandchildren|mother|grandmother|daughter|kitchen|village|youth)|i grew up|i(?:['’]m| am) (?:a real person|human|a human)"),
  own("cuando (?:yo )?era (?:niña|joven|pequeña)|mi (?:difunto )?(?:marido|madre|abuela|hija|cocina|pueblo)|mis nietos|crecí en|soy (?:una persona real|humana)"),
  own("als ich (?:klein|jung|ein kind|ein mädchen) war|mein (?:verstorbener )?mann|meine (?:enkel\\p{L}*|mutter|großmutter|tochter|küche)|mein dorf|bin .{0,20}aufgewachsen|ich bin ein(?:e)? (?:echte[rn]? )?mensch|ich bin eine echte person"),
  own("quando ero (?:piccola|giovane|bambina)|mio (?:defunto )?marito|i miei nipoti|mia (?:madre|nonna|figlia|cucina)|sono cresciuta|sono (?:una persona vera|umana)"),
  own("quando eu era|meu (?:falecido )?marido|meus netos|minha (?:mãe|avó|filha|cozinha|aldeia)|cresci em|sou (?:uma pessoa real|humana)"),
  own("toen ik (?:klein|jong|een kind|een meisje) was|mijn (?:overleden )?(?:man|kleinkinderen|moeder|oma|dochter|keuken|dorp)|ben opgegroeid|ik ben een (?:echt )?mens"),
  own("(?:عندما|لما|ملي|فاش) كنت (?:صغيرة|طفلة|شابة)|زوجي|أحفادي|والدتي|جدتي|مطبخي|أنا إنسانة"),
  own("(?:mlli|melli|fach) kont sghira|rajli|mma dyali|wladi"),
];

export function withoutInventedPast(text: string): string {
  return sentences(text).filter((s) => !PAST.some((p) => p.test(s))).join("").trim();
}
