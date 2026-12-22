package ma.marocsphere.modules.landmarks.models;

/**
 * What a landmark is (3.8, D-60): fixed codes the frontends translate. The CSV import refuses any
 * other value; it accepts them in any case, with spaces or hyphens for the underscores.
 */
public enum LandmarkCategory {
	MOSQUE, MADRASA, PALACE, KASBAH, MEDINA, SOUK, SQUARE, GARDEN, MUSEUM, MONUMENT, FORTIFICATION,
	ARCHAEOLOGICAL_SITE, RELIGIOUS_SITE, NATURAL_SITE, BEACH, OTHER
}
