package me.instander.mod;

/**
 * Quality and playback overrides for photos, video autoplay, and story auto-advance.
 */
public final class QualityTweaks {
    private QualityTweaks() {}

    /**
     * Raises or bypasses the 1080px width cap in LX/06mo.A03 when max quality is enabled.
     */
    public static int adjustMaxImageWidth(int widthCap) {
        if (ModConfig.isMaxQuality()) {
            return Math.max(widthCap, 4096);
        }
        return widthCap;
    }

    /**
     * Overrides Instagram's ig_disable_video_autoplay result when enabled.
     */
    public static boolean shouldDisableVideoAutoplay(boolean original) {
        return original || ModConfig.isDisableVideoAutoplay();
    }

    /**
     * Overrides Instagram's disable_story_autoplay result in LX/0JXN.A0F when enabled.
     */
    public static boolean shouldDisableStoryAutoplay(boolean original) {
        return original || ModConfig.isDisableStoryAutoplay();
    }
}
