/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package chiptunesynth.songs;

import chiptunesynth.ChiptuneSong;
import chiptunesynth.Track;

/**
 *
 * @author dylan
 */
public class HyruleTempleSong implements ChiptuneSong {

  // Only long notes get vibrato, and only after they have settled. A short
  // note ends before the delay does.
  private static Track lead() {
    return new Track().withDefaults(LEAD_VOL, LEAD_DUTY)
                      .withVibrato(0.18, 6, 20);
  }

  private static Track getIntro() {
    Track t = lead();
    /* INTRO, SIX BARS */
    for (int introBar = 1; introBar <= 4; ++introBar) {
      for (int eighth = 1; eighth <= 8; ++eighth) {
        switch (eighth % 3) {
          case 1:
            if (introBar == 1) t.addNotes(D5, E);
            else if (introBar % 2 == 0) t.addNotes(DS5, E);
            else t.addNotes(E5, E);
            break;
          case 2:
            t.addNotes(AS4, E);
            break;
          default:
            t.addNotes(G4, E);
            break;
        }
      }
    }
    t.withDecay(STACCATO).addNotes(G4, E, G4, Q, G4, Q, G4, DQ);
    t.withDecay(LEGATO).addNotes(AS4, DQ, A4, DQ, GS4, Q);
    /* END INTRO */
    return t;
  }
  
  private static Track getVerse() {
    Track t = lead();
    /* VERSE, EIGHT BARS */
    
    int[] verseBarPattern = {
      G4, E*5, A4, E, AS4, E, D5, E,
      DS5, DQ, AS4, DQ, DS5, Q,
      E5, DQ, AS4, DQ, E5, Q,
      DS5, Q, G5, E, F5, Q, DS5, DQ
    };
    
    for (int verseBarChunk = 1; verseBarChunk <= 2; ++verseBarChunk) {
      t.addNotes(verseBarPattern);
    }
    
    /* END VERSE */
    return t;
  }
  
  private static Track getPreChorus() {
    Track t = lead();
    /* PRE-CHORUS, EIGHT BARS */
      
    // every in-between eighth-rest is folded into the note before it, so an
    // eighth + eighth-rest (E + E) becomes one quarter (Q). same 96 frames per
    // bar, but the line now sustains through the gap instead of being hard-cut
    // to silence by the rest (see PulseChannel.noteOff). the downbeat rest that
    // opens each even bar is a real syncopation, so it stays a rest.
    int[] barsTwoFourAndSix = {R, Q, D5, Q, FS5, Q, A5, Q};

    int[] oddBarFirstFour = {D5, E, D5, Q, D5, Q, D5, E};

    for (int preChorusBars = 1; preChorusBars <= 8; ++preChorusBars) {

      if (preChorusBars % 2 > 0) {

        t.addNotes(oddBarFirstFour);

        boolean isBar1orBar5 = (preChorusBars - 1) % 4 == 0;
        if (isBar1orBar5)
          t.addNotes(C5, Q);
        else if (preChorusBars == 3) {
          t.addNotes(DS5, Q);
        }
        else {
          t.addNotes(F5, Q);
        }
      } else {
        if (preChorusBars == 8) {
          t.addNotes(R, DQ, DS5, DQ, D5, Q);
        }
        else {
          t.addNotes(barsTwoFourAndSix);
        }
      }
    }
    
    t.withDecay(LEGATO);
    
    /* END PRE-CHORUS */
    return t;
  }
  
  private static Track getChorus() {
    Track t = lead();
    /* CHORUS, NINE BARS */
    
    int[] barSeqOneTwoFiveSix = {
      C5, E, A4, E, AS4, E, C5, Q, AS4, E, A4, Q,
      A4, E, FS4, E, G4, E, A4, Q, G4, E, FS4, Q
    };
    
    t.addNotes(barSeqOneTwoFiveSix);
    t.addNotes(F5, E, C5, E, D5, E, DS5, Q, D5, E, C5, Q); // bar 3
    t.addNotes(C5, E, GS4, E, AS4, E, C5, Q, D5, E, DS5, Q); // bar 4
    t.addNotes(barSeqOneTwoFiveSix);
    
    /* bar 7 */
    t.withDecay(STACCATO).addNotes(D4, E, D4, E, R, E);
    t.withDecay(TENUTO).addNotes(DS4, 5*E);
    /* bar 8 */
    t.withDecay(STACCATO).addNotes(D4, E, D4, E, R, E);
    t.withDecay(TENUTO).addNotes(FS4, Q, A4, Q, C5, E);
    /* bar 9 */
    t.withDecay(TENUTO).addNotes(D4, W);
    t.withDecay(LEGATO);
    
    /* END CHORUS */
    return t;
  }
  
  private static Track getBridge() {
    Track t = lead();
    /* BRIDGE, EIGHT BARS */
    
    t.addNotes(D5, E*5, C5, Q, AS4, E); // bar 1
    t.addNotes(A4, SX, AS4, SX, C5, SX, D5, SX, DS5, SX, F5, SX); // bar 2
    t.addNotes(F5, 5*E, DS5, Q, D5, E); // bar 3
    t.addNotes(DS5, SX, D5, SX, C5, SX, D5, SX, DS5, SX, F5, SX); // bar 4
    t.addNotes(G5, 5*E, G4, Q, A4, E); // bar 5
    t.addNotes(B4, SX, C5, SX, D5, SX, E5, SX, F5, SX, G5, SX); // bar 6
    t.addNotes(F5, 5*E, DS5, Q, D5, E); // bar 7
    t.addNotes(DS5, SX, D5, SX, C5, SX, D5, SX, DS5, SX, F5, SX); // bar 8

    /* END BRIDGE */
    return t;
  }
  
  /* ===================================================================
   * ACCOMPANIMENT
   *
   * Two sources: the palace theme of Zelda II on the NES, and the Melee
   * arrangement of it. Melee keeps the NES lines and builds a band around
   * them, so the two fit together. Key center is G minor.
   *
   *                pulse 2              triangle          drums
   *   intro        pad, rising run      G pedal           toms, then hits
   *   verse 1      3-note broken chord  NES bass line     half time (Melee)
   *   pre-chorus   hits with the lead   hits              hits, then space
   *   verse 2      3-note broken chord  octave pump       full backbeat
   *   chorus       3-note broken chord  NES bass line     backbeat, then toms
   *   bridge 1     soft swelling pad    NES bass line     backbeat
   *   bridge 2     running 16ths (NES)  NES bass line     backbeat, 16th hats
   *   pre-chorus   hits with the lead   hits              hits with fills
   *
   * The broken chords have 3 notes and a bar has 8 eighths, so the accents
   * fall 3 + 3 + 2. This is the engine of the whole theme.
   *
   * Every section is a whole number of 96-frame bars, so all four channels
   * share one frame length and loop together.
   * =================================================================== */

  /* === HARMONY (pulse 2) === */

  private static final double ARP_VOL = 0.40;
  private static final double RUN_VOL = 0.34;   // busy, so it sits lower
  private static final double HIT_VOL = 0.50;

  // broken chords, one for each bar. only the top note moves: D, Eb, E, Eb
  private static final int[][] VERSE_CHORDS = {
    {D4, AS3, G3}, {DS4, AS3, G3}, {E4, AS3, G3}, {DS4, AS3, G3}
  };
  private static final int[] CHORUS_D7 = {FS4, C4, A3};
  private static final int[] CHORUS_FM = {GS3, C4, F4};

  // running 16ths: up four chord tones to the fifth, and back down
  private static final int[] RUN_GM = {G3, AS3, D4, G4, AS4, G4, D4, AS3};
  private static final int[] RUN_FM = {GS3, C4, F4, GS4, C5, GS4, F4, C4};
  private static final int[] RUN_EM = {G3, B3, E4, G4, B4, G4, E4, B3};

  // gm gm fm fm em em fm fm
  private static final int[] BRIDGE_PADS = {AS3, AS3, GS3, GS3, G3, G3, GS3, GS3};
  private static final int[][] BRIDGE_RUNS = {RUN_GM, RUN_FM, RUN_EM, RUN_FM};

  private static Track harmony(double vol) {
    return new Track().withDefaults(vol, HARMONY_DUTY);
  }

  private static Track pad(int... tones) {
    Track t = harmony(HARMONY_VOL).withSwell().withDecay(SOSTENUTO);
    for (int tone : tones) {
      t.addNotes(tone, W);
    }
    return t;
  }

  // one bar of equal notes that cycles through a chord
  private static void cycleBar(Track t, int[] chord, int noteFrames) {
    for (int i = 0; i < W / noteFrames; ++i) {
      t.addNotes(chord[i % chord.length], noteFrames);
    }
  }

  private static Track harmonyIntro() {
    Track t = new Track().addNotes(pad(AS3, AS3, AS3));
    // bar 4: Melee's string run climbs from the low C into the unison hits
    int[] run = {C3, D3, DS3, G3, A3, AS3, C4, D4, DS4, G4, A4, AS4, C5, DS5};
    Track climb = harmony(HARMONY_VOL).addNotes(R, E);
    for (int i = 0; i < run.length; ++i) {
      climb.withVolume(HIT_VOL * (0.4 + 0.6 * i / (run.length - 1)))
           .addNotes(run[i], S);
    }
    // bar 5: a fourth below the lead's hits. bar 6: a fourth below its descent
    Track hits = harmony(HIT_VOL).withDecay(STACCATO)
        .addNotes(D4, E, D4, Q, D4, Q, D4, DQ)
        .withDecay(LEGATO).addNotes(F4, DQ, E4, DQ, DS4, Q);
    return t.addNotes(climb).addNotes(hits);
  }

  private static Track harmonyVerse() {
    Track t = harmony(ARP_VOL);
    for (int bar = 0; bar < 8; ++bar) {
      cycleBar(t, VERSE_CHORDS[bar % 4], E);
    }
    return t;
  }

  private static Track harmonyPreChorus() {
    Track t = harmony(HIT_VOL);
    for (int pair = 1; pair <= 4; ++pair) {
      t.addNotes(FS4, E, FS4, Q, FS4, Q, FS4, E, FS4, Q);
      if (pair == 4) {
        t.addNotes(R, DQ, FS4, DQ, FS4, Q);
      } else {
        t.addNotes(R, Q, D4, Q, FS4, Q, A4, Q);  // an octave under the lead
      }
    }
    return t;
  }

  private static Track harmonyChorus() {
    Track t = harmony(ARP_VOL);
    int[][] chords = {CHORUS_D7, CHORUS_D7, CHORUS_FM, CHORUS_FM,
                      CHORUS_D7, CHORUS_D7};
    for (int[] chord : chords) {
      cycleBar(t, chord, E);
    }
    t.withVolume(HIT_VOL)
     .withDecay(STACCATO).addNotes(A3, E, A3, E, R, E)
     .withDecay(TENUTO).addNotes(A3, 5*E)
     .withDecay(STACCATO).addNotes(A3, E, A3, E, R, E)
     .withDecay(TENUTO).addNotes(A3, Q, D4, Q, FS4, E);
    // the breakdown bar belongs to the toms
    return t.addNotes(R, H).withSwell().withDecay(SOSTENUTO).addNotes(FS3, H);
  }

  private static Track harmonyBridgeRuns() {
    Track t = harmony(RUN_VOL);
    for (int[] run : BRIDGE_RUNS) {
      cycleBar(t, run, S);
      cycleBar(t, run, S);
    }
    return t;
  }

  /* === BASS (triangle) === */

  // The triangle has no volume control, so its rhythm comes from the gaps.
  // The NES line plays each eighth for two thirds of its length.
  private static final int PLUCK = 8;

  // Bass bars as eighth-note slots. R is a slot with no new note.
  private static final int[][] VERSE_BASS = {
    {G2, R, D2,  G2, R, D2,  AS2, D2},
    {G2, R, DS2, G2, R, DS2, AS2, DS2},
    {G2, R, E2,  G2, R, E2,  AS2, E2},
    {G2, R, DS2, G2, R, DS2, AS2, DS2}
  };
  private static final int[] HITS_BASS = {D2, D2, R, D2, R, D2, D2, R};
  private static final int[] STEPS_BASS = {R, R, D2, R, FS2, R, A2, R};
  private static final int[] TURN_BASS = {R, R, R, FS2, R, R, A2, R};

  private static final int[] D7_BASS = {D2, A2, FS2, D2, R, C3, A2, R};
  private static final int[] FM_BASS = {F2, C3, GS2, F2, R, C3, GS2, R};
  private static final int[][] CHORUS_BASS = {
    D7_BASS, D7_BASS, FM_BASS, FM_BASS, D7_BASS, D7_BASS,
    {FS2, FS2, R, FS2, R, FS2, FS2, FS2},
    {FS2, FS2, R, D2, R, FS2, R, D2}
  };

  private static final int[][] BRIDGE_BASS = {
    {G2, D2, G2, AS2}, {F2, C2, F2, GS2}, {E2, B2, E2, G2}, {F2, C2, F2, GS2}
  };

  private static Track bass() {
    return new Track().withDefaults(BASS_VOL, BASS_DUTY);
  }

  private static void pluckBar(Track t, int[] slots) {
    for (int pitch : slots) {
      if (pitch == R) {
        t.addNotes(R, E);
      } else {
        t.addNotes(pitch, PLUCK, R, E - PLUCK);
      }
    }
  }

  // one bar of driving eighth-note octave bass on the given root
  private static void octaveBar(Track t, int root) {
    int hi = root + 12;
    t.addNotes(root, E, hi, E, root, E, hi, E,
               root, E, hi, E, root, E, hi, E);
  }

  private static Track bassIntro() {
    Track t = bass();
    for (int bar = 1; bar <= 4; ++bar) {
      t.addNotes(G2, W);
    }
    t.addNotes(G2, PLUCK, R, E - PLUCK, G2, PLUCK, R, Q - PLUCK,
               G2, PLUCK, R, Q - PLUCK, G2, DQ);
    return t.addNotes(AS2, DQ, A2, DQ, GS2, Q);   // Bb  Am  Ab
  }

  private static Track bassVerse(boolean driving) {
    Track t = bass();
    for (int bar = 0; bar < 8; ++bar) {
      if (driving) {
        octaveBar(t, G2);
      } else {
        pluckBar(t, VERSE_BASS[bar % 4]);
      }
    }
    return t;
  }

  private static Track bassPreChorus() {
    Track t = bass();
    for (int pair = 1; pair <= 4; ++pair) {
      pluckBar(t, HITS_BASS);
      pluckBar(t, pair == 4 ? TURN_BASS : STEPS_BASS);
    }
    return t;
  }

  private static Track bassChorus() {
    Track t = bass();
    for (int[] slots : CHORUS_BASS) {
      pluckBar(t, slots);
    }
    return t.addNotes(D2, H, R, H);
  }

  private static Track bassBridge() {
    Track t = bass();
    for (int[] halfBar : BRIDGE_BASS) {
      for (int half = 0; half < 4; ++half) {
        pluckBar(t, halfBar);
      }
    }
    return t;
  }

  /* === DRUMS (noise) === */

  // Drum mix. KICK is intercepted by the synth's KickVoice and ignores
  // this level; SNARE/HIHAT play on the noise channel.
  private static final double KICK_VOL   = 0.9;
  private static final double SNARE_VOL  = 0.55;
  private static final double HIHAT_VOL  = 0.28;
  private static final double GHOST_VOL  = 0.13;   // the 16ths between hats
  private static final double CYMBAL_VOL = 0.45;
  private static final double TOM_VOL    = 0.62;

  /* Drum bars are strings with one letter for each 16th:
   *   K kick   S snare   h hat   g ghost hat   C cymbal   . rest
   *   - let the cymbal ring   1..6 toms, from high to low */
  private static final int[] TOMS = {A3, G3, F3, D3, B2, G2};

  private static final String VERSE_HALF_TIME = "K.h.h.K.h.K.S.K.";
  private static final String VERSE_BACKBEAT  = "K.h.S.K.h.K.S.K.";
  private static final String BRIDGE_BEAT     = "K.h.S.K.h.K.S.h.";
  private static final String BRIDGE_16THS    = "KghgSgKghgKgSghg";

  private static final String[] INTRO_DRUMS = {
    "................", "................", "................",
    "..........123456",                       // toms under the string run
    "K.K...K...K.h.K.", "C-h.h.K.h.h.S.h."
  };

  // hits with the band, then almost nothing under the three rising notes
  private static final String HITS = "S.K...K...K.S...";
  private static final String[] PRE_CHORUS_DRUMS = {
    HITS, "h...h...h...h...",
    HITS, "h...h...h.KKS...",
    HITS, "h...h...h...2345",
    HITS, "h...h.C-----C---"
  };
  // the second time, the band no longer leaves the holes empty
  private static final String[] PRE_CHORUS_FILLS = {
    HITS, "h...h.1.2.3.4...",
    HITS, "h.K.S..SS.K.S.K.",
    HITS, "S.K.S.K.S.SSSKS.",
    HITS, "h..21.C-3.4.C-6."
  };

  private static final String CHORUS_BEAT = "K.h.S.K.h.K.S.K.";
  private static final String[] CHORUS_DRUMS = {
    "C-h.S.K.h.K.S.K.", CHORUS_BEAT, CHORUS_BEAT, CHORUS_BEAT,
    CHORUS_BEAT, CHORUS_BEAT,
    "K.K.h.C---234.K.", "S.K.h.S...K.4.K.",
    "C-234.1.1.4.5.6."                        // breakdown: the toms alone
  };

  private static void drumBar(Track t, String steps) {
    for (int i = 0; i < steps.length(); ++i) {
      char step = steps.charAt(i);
      switch (step) {
        case 'K': hit(t, KICK, KICK_VOL); break;
        case 'S': hit(t, SNARE, SNARE_VOL); break;
        case 'h': hit(t, HIHAT, HIHAT_VOL); break;
        case 'g': hit(t, HIHAT, GHOST_VOL); break;
        case 'C':
          // a rest cuts the noise channel, so the ring is one long note
          int ring = ringLength(steps, i);
          t.withVolume(CYMBAL_VOL).addNotes(CYMBAL, ring * S);
          i += ring - 1;
          break;
        case '.': t.addNotes(R, S); break;
        default:  hit(t, TOMS[step - '1'], TOM_VOL); break;
      }
    }
  }

  // the cymbal at this step, plus the '-' steps after it
  private static int ringLength(String steps, int start) {
    int end = start + 1;
    while (end < steps.length() && steps.charAt(end) == '-') {
      ++end;
    }
    return end - start;
  }

  // a 3-frame hit and a 3-frame gap = one 16th
  private static void hit(Track t, int voice, double vol) {
    t.withVolume(vol).addNotes(voice, T, R, T);
  }

  private static Track drums(String... bars) {
    Track t = new Track().withDefaults(DRUM_VOL, DRUM_DUTY);
    for (String bar : bars) {
      drumBar(t, bar);
    }
    return t;
  }

  private static Track drumLoop(String bar) {
    return drums(bar, bar, bar, bar, bar, bar, bar, bar);
  }

  /* === FORM ===
   * intro  verse 1  pre-chorus | verse 2  chorus  bridge x2  pre-chorus |
   * The part between the bars loops, as in both games. The intro plays once. */

  private static final int BARS_BEFORE_LOOP = 6 + 8 + 8;

  @Override
  public int getLoopStartFrames() {
    return BARS_BEFORE_LOOP * W;
  }

  @Override
  public Track getLead() {
    return new Track()
        .addNotes(getIntro()).addNotes(getVerse()).addNotes(getPreChorus())
        .addNotes(getVerse()).addNotes(getChorus())
        .addNotes(getBridge()).addNotes(getBridge())
        .addNotes(getPreChorus());
  }

  @Override
  public Track getHarmony() {
    return new Track()
        .addNotes(harmonyIntro()).addNotes(harmonyVerse())
        .addNotes(harmonyPreChorus())
        .addNotes(harmonyVerse()).addNotes(harmonyChorus())
        .addNotes(pad(BRIDGE_PADS)).addNotes(harmonyBridgeRuns())
        .addNotes(harmonyPreChorus());
  }

  @Override
  public Track getBass() {
    return new Track()
        .addNotes(bassIntro()).addNotes(bassVerse(false))
        .addNotes(bassPreChorus())
        .addNotes(bassVerse(true)).addNotes(bassChorus())
        .addNotes(bassBridge()).addNotes(bassBridge())
        .addNotes(bassPreChorus());
  }

  @Override
  public Track getDrums() {
    return new Track()
        .addNotes(drums(INTRO_DRUMS)).addNotes(drumLoop(VERSE_HALF_TIME))
        .addNotes(drums(PRE_CHORUS_DRUMS))
        .addNotes(drumLoop(VERSE_BACKBEAT)).addNotes(drums(CHORUS_DRUMS))
        .addNotes(drumLoop(BRIDGE_BEAT)).addNotes(drumLoop(BRIDGE_16THS))
        .addNotes(drums(PRE_CHORUS_FILLS));
  }

  @Override
  public double getTempoScale() {
    return 1.034;
  }

}
