/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package chiptunesynth;

/**
 * A triangle channel.
 *
 * real NES hardware walks a 32-step sequence: DAC levels 0 up to 15, then 15
 * back down to 0. the staircase is part of the distinctive character.
 *
 * the channel has no volume and no "off" level. a note-off only stops the
 * walk, and the DAC keeps holding whatever level it was on. dropping to zero
 * instead makes a loud click at the end of a bass note.
 *
 * @author dylan
 */
class TriangleChannel {

  private static final int STEPS = 32;

  double phase = 0;
  double freq = 0;
  boolean active = false;

  void noteOn(double frequency) {
    this.freq = frequency;
    this.active = true;
  }

  // mid-note pitch update (phase preserved)  lets the bass slide and
  // vibrato the same way the pulse channels do.
  void setFrequency(double frequency) {
    this.freq = frequency;
  }

  // stop the step sequence. sample() then holds the current level.
  void noteOff() {
    this.active = false;
  }

  // always full scale: the DAC is never disconnected, so even a stopped
  // channel has a level for the mixer to read.
  double amplitude() {
    return 1.0;
  }

  double sample() {
    if (active && freq > 0) {
      phase += freq / ChiptuneSynth.SAMPLE_RATE;
      if (phase >= 1.0) {
        phase -= 1.0;
      }
    }
    int step = (int) (phase * STEPS);
    int level = step < STEPS / 2 ? step : STEPS - 1 - step;   // 0..15
    return level / 7.5 - 1.0;                                 // -1..+1
  }

}
