package ma.marocsphere.core.common;

/** One value a list can be filtered by, and how many results it gives on its own (P2.8, D-88). */
public record FilterChoice(String value, long count) {
}
