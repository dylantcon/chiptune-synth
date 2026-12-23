package chiptunesynth;

/**
 * One drum sample for the 2A03's sample channel (the DMC).
 *
 * The chip stores sound as 1-bit steps. A 1 moves the output level up by 2 and
 * a 0 moves it down by 2. One byte holds 8 steps, and the lowest bit plays
 * first. This is delta modulation: the data says how the level changes, and
 * not what the level is.
 *
 * @author dylan
 */
public final class DmcSample {

  // CPU cycles per step for the 16 NTSC rates. rate 15 is the fastest.
  private static final int[] RATE_CYCLES = {428, 380, 340, 320, 286, 254, 226,
      214, 190, 160, 142, 128, 106, 84, 72, 54};

  final byte[] data;
  final double stepsPerSecond;
  final int startLevel;

  /**
   * @param rate       hardware rate register, 0-15
   * @param startLevel output level when the sample starts, 0-127
   * @param hex        the sample bytes as hexadecimal text
   */
  public DmcSample(int rate, int startLevel, String hex) {
    this.stepsPerSecond = stepsPerSecond(rate);
    this.startLevel = startLevel;
    this.data = new byte[hex.length() / 2];
    for (int i = 0; i < data.length; i++) {
      data[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
    }
  }

  /**
   * A hit that plays no sound. It stops the current sample and moves the
   * output to a level. Drivers use this to end a sampled bass note.
   */
  public static DmcSample stopAt(int level) {
    return new DmcSample(0, level, "");
  }

  /** Speed of a hardware rate, 0-15. A faster rate gives a higher pitch. */
  public static double stepsPerSecond(int rate) {
    return NoiseChannel.CPU_HZ / RATE_CYCLES[rate];
  }

  int steps() {
    return data.length * 8;
  }

  boolean stepUp(int step) {
    return (data[step / 8] >> (step % 8) & 1) != 0;
  }
}
