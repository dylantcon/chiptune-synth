package chiptunesynth.songs;

import chiptunesynth.ChiptuneSong;
import chiptunesynth.Track;

/**
 * Korobeiniki, as arranged by Hirokazu Tanaka for Tetris on the Game Boy
 * (the "Type A" music).
 *
 * The notes come from the game's own sound data, not from a MIDI. The Game Boy
 * driver ticks at about 60 Hz and its length table is 3, 6, 12, 24, 48, 96
 * frames, which is exactly our T, S, E, Q, H, W. So every duration is 1:1.
 *
 * FORM: A A B, 8 bars each, 24 bars in total. The B theme has two halves. The
 * first half rests on GS3. The second half climbs to A4 and stops on GS4, and
 * that is the turnaround back to the A theme.
 *
 * CHANNEL MAP: the Game Boy has the same shape as the 2A03. Its two pulses map
 * to ours, its wave channel plays a triangle wave here, and its noise channel
 * only plays an off-beat tick. The original has no kick and no snare.
 *
 * ARTICULATION: in the A theme every note starts at full level and fades out,
 * so repeated notes are heard as separate plucks. The B theme has no fade, so
 * its long notes sing.
 *
 * @author dylan
 */
public class KorobeinikiSong implements ChiptuneSong {

  /* === GAME BOY VOLUME, ENVELOPE AND DUTY === */
  // Amplitude for one Game Boy volume step (0-15). The Game Boy mixes its
  // channels linearly, but the 2A03 mixer makes the triangle louder than the
  // pulses. The 1.6 restores the original lead-to-bass balance.
  private static final double GB_STEP = 1.6 / 15;

  // the hardware envelope drops one volume step every (pace / 64) seconds
  private static final double GB_ENVELOPE_HZ = 64.0;

  private static final int LEAD_A_STEPS = 8, LEAD_A_PACE = 4;
  private static final int HARMONY_A_STEPS = 4, HARMONY_A_PACE = 3;
  private static final int LEAD_B_STEPS = 5;
  private static final int HARMONY_B_STEPS = 3;
  private static final double TICK_VOL = 0.9;

  // both pulses are full square waves for the whole song
  private static final double SQUARE = 0.50;

  // the driver's slow, shallow pitch wobble. it starts after half a second,
  // so only the long B theme notes reach it.
  private static final double VIB_SEMIS = 0.09;
  private static final double VIB_HZ = 6.0;
  private static final int VIB_DELAY = 30;

  private static final int BARS = 24;

  // decay rate that fades a note from this volume to silence at this pace
  private static double fade(int steps, int pace) {
    return GB_ENVELOPE_HZ / (steps * pace);
  }

  private static Track pluckVoice(int steps, int pace) {
    return new Track().withDefaults(steps * GB_STEP, SQUARE)
        .withDecay(fade(steps, pace));
  }

  private static Track singVoice(int steps) {
    return new Track().withDefaults(steps * GB_STEP, SQUARE)
        .withDecay(SOSTENUTO)
        .withVibrato(VIB_SEMIS, VIB_HZ, VIB_DELAY);
  }

  /* === LEAD (pulse 1) === */

  private static Track leadA() {
    return pluckVoice(LEAD_A_STEPS, LEAD_A_PACE).addNotes(
        E5, Q, B4, E, C5, E, D5, Q, C5, E, B4, E,   // bar 1  E7
        A4, Q, A4, E, C5, E, E5, Q, D5, E, C5, E,   // bar 2  Am
        B4, DQ, C5, E, D5, Q, E5, Q,                // bar 3  E7
        C5, Q, A4, Q, A4, Q, R, Q,                  // bar 4  Am
        R, E, D5, Q, F5, E, A5, Q, G5, E, F5, E,    // bar 5  Dm
        E5, DQ, C5, E, E5, Q, D5, E, C5, E,         // bar 6  C
        B4, Q, B4, E, C5, E, D5, Q, E5, Q,          // bar 7  E7
        C5, Q, A4, Q, A4, Q, R, Q                   // bar 8  Am
    );
  }

  private static Track leadB() {
    return singVoice(LEAD_B_STEPS).addNotes(
        E4, H, C4, H,                               // bar 1  Am
        D4, H, B3, H,                               // bar 2  E7
        C4, H, A3, H,                               // bar 3  Am
        GS3, DH, R, Q,                              // bar 4  E7, half way
        E4, H, C4, H,                               // bar 5  Am
        D4, H, B3, H,                               // bar 6  E7
        C4, Q, E4, Q, A4, H,                        // bar 7  Am, the climb
        GS4, H, R, H                                // bar 8  E7, turnaround
    );
  }

  @Override
  public Track getLead() {
    return leadA().addNotes(leadA()).addNotes(leadB());
  }

  /* === HARMONY (pulse 2) === */

  private static Track harmonyA() {
    return pluckVoice(HARMONY_A_STEPS, HARMONY_A_PACE).addNotes(
        B4, Q, GS4, E, A4, E, B4, E, E5, S, D5, S, A4, E, GS4, E,   // bar 1
        E4, DQ, A4, E, C5, E, R, E, B4, E, A4, E,                   // bar 2
        GS4, S, GS4, S, E4, E, GS4, E, A4, E, B4, Q, C5, Q,         // bar 3
        A4, Q, E4, Q, E4, Q, R, Q,                                  // bar 4
        D3, E, F4, Q, A4, E, C5, E, C5, S, C5, S, B4, E, A4, E,     // bar 5
        G4, DQ, E4, E, G4, E, A4, S, G4, S, F4, E, E4, E,           // bar 6
        GS4, E, E4, E, GS4, E, A4, E, B4, E, GS4, E, C5, E, GS4, E, // bar 7
        A4, S, C5, S, E4, S, R, S, E4, Q, E4, Q, R, Q               // bar 8
    );
  }

  private static Track harmonyB() {
    return singVoice(HARMONY_B_STEPS).addNotes(
        C4, H, A3, H,                               // bar 1
        B3, H, GS3, H,                              // bar 2
        A3, H, E3, H,                               // bar 3
        E3, H, B3, Q, R, Q,                         // bar 4
        C4, H, A3, H,                               // bar 5
        B3, H, GS3, H,                              // bar 6
        A3, Q, C4, Q, E4, H,                        // bar 7
        D4, H, R, H                                 // bar 8
    );
  }

  @Override
  public Track getHarmony() {
    return harmonyA().addNotes(harmonyA()).addNotes(harmonyB());
  }

  /* === BASS (triangle) === */

  private static Track bassVoice() {
    return new Track().withDefaults(BASS_VOL, BASS_DUTY);
  }

  // one bar of eighth notes. pass R for a gap.
  private static int[] eighths(int... pitches) {
    int[] bar = new int[pitches.length * 2];
    for (int i = 0; i < pitches.length; i++) {
      bar[2 * i] = pitches[i];
      bar[2 * i + 1] = E;
    }
    return bar;
  }

  private static Track bassA() {
    return bassVoice()
        .addNotes(eighths(E2, E3, E2, E3, E2, E3, E2, E3))       // bar 1
        .addNotes(eighths(A2, A3, A2, A3, A2, A3, A2, A3))       // bar 2
        .addNotes(eighths(GS2, GS3, GS2, GS3, E2, E3, E2, E3))   // bar 3
        .addNotes(eighths(A2, A3, A2, A3, A2, A3, B2, C3))       // bar 4
        .addNotes(eighths(D3, D2, R, D2, R, D2, A2, F2))         // bar 5
        .addNotes(eighths(C2, C3, R, C3, C2, G2, G2, R))         // bar 6
        .addNotes(eighths(B2, B3, R, B3, R, E3, R, GS3))         // bar 7
        .addNotes(A2, E, E3, E, A2, E, E3, E, A2, Q, R, Q);      // bar 8
  }

  // half of the B theme. the original plays it twice.
  private static Track bassHalfB() {
    return bassVoice()
        .addNotes(eighths(A3, E4, A3, E4, A3, E4, A3, E4))       // bar 1
        .addNotes(eighths(GS3, E4, GS3, E4, GS3, E4, GS3, E4))   // bar 2
        .addNotes(eighths(A3, E4, A3, E4, A3, E4, A3, E4))       // bar 3
        .addNotes(GS3, E, E4, E, GS3, E, E4, E, R, H);           // bar 4
  }

  @Override
  public Track getBass() {
    return bassA().addNotes(bassA())
        .addNotes(bassHalfB()).addNotes(bassHalfB());
  }

  /* === DRUMS (noise) === */

  // a rest, then a one-frame tick of the brightest noise. the original tick
  // lasts 23 ms, which is a little over one frame.
  private static void offbeatTick(Track t) {
    t.addNotes(R, E, NZ0, 1, R, E - 1);
  }

  private static Track drumPair() {
    Track t = new Track().withDefaults(TICK_VOL, DRUM_DUTY)
        .withDecay(SOSTENUTO);
    offbeatTick(t);                                 // bar 1
    offbeatTick(t);
    t.addNotes(R, E, NZ0, 1, R, S - 1, NZ0, 1, R, S - 1);
    offbeatTick(t);
    offbeatTick(t);                                 // bar 2
    offbeatTick(t);
    offbeatTick(t);
    t.addNotes(NZ0, 1, R, E - 1, NZ0, 1, R, E - 1);
    return t;
  }

  @Override
  public Track getDrums() {
    Track drums = new Track();
    for (int bar = 0; bar < BARS; bar += 2) {
      drums.addNotes(drumPair());
    }
    return drums;
  }
}
