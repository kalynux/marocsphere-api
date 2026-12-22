package ma.marocsphere.modules.guides.events;

/**
 * A guide may have entered or left the marketplace: published after every change to the
 * account switch, the certification or the guide's own {@code available} switch, inside the
 * same transaction when there is one. {@code listed} is the state after the change. Listeners
 * keep their copy (the experiences' {@code guideListed}) in step, so it may repeat the state.
 */
public record GuideListingChanged(String guideId, boolean listed) {
}
