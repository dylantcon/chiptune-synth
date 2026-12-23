package chiptunesynth;

/**
 * The 2A03 sample channel. It plays one {@link DmcSample} at a time.
 *
 * The output is a 7-bit level, 0-127. When a sample ends, the level stays
 * where it is, as on the real chip.
 *
 * @author dylan
 */
class DmcChannel {

  private static final int MAX_LEVEL = 127;

  private DmcSample sample;
  private int step;
  private double phase;
  private int level;

  void trigger(DmcSample s) {
    this.sample = s;
    this.step = 0;
    this.phase = 0;
    this.level = s.startLevel;
  }

  void stop() {
    this.sample = null;
  }

  // the level for the mixer, 0..127. call once per output sample.
  double level() {
    if (sample != null) {
      phase += sample.stepsPerSecond / ChiptuneSynth.SAMPLE_RATE;
      while (phase >= 1.0 && step < sample.steps()) {
        phase -= 1.0;
        move(sample.stepUp(step++) ? 2 : -2);
      }
      if (step >= sample.steps()) {
        sample = null;
      }
    }
    return level;
  }

  // the chip ignores a step that would leave the 0..127 range
  private void move(int delta) {
    if (level + delta >= 0 && level + delta <= MAX_LEVEL) {
      level += delta;
    }
  }
}
