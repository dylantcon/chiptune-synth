/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package chiptunesynth;

import java.util.ArrayList;
import java.util.List;

// a monophonic sequence of notes for one channel
public class Track {

  public final List<Note> notes = new ArrayList<>();
  // the four duty cycles of the 2A03, by register value
  private static final double[] DUTY = {0.125, 0.25, 0.50, 0.75};

  int cursor = 0;
  int framesLeft = 0;

  // live playback state the synth's per-frame modulation tick reads/writes
  Note cur = null;                 // note currently sounding on this track
  int elapsed = 0;                 // frames since cur started (0 on frame 1)
  boolean started = false;         // true only on the frame cur (re)triggered
  double prevMidi = Double.NaN;    // last real pitch (slide source / memory)
  double glideFrom = Double.NaN;   // portamento origin for the current note
  int seekElapsed = 0;             // seek(): resume this far into the note

  private double defaultVolume = 0.7;
  private double defaultDuty = 0.25;
  private double currentDecay = 0.6;        // state for subsequent addNotes
  // Hard cut by default: the existing songs are composed against a note-off
  // that stops dead, so a release stays OPT-IN via withRelease(...). Only the
  // pulse voices honor it (the triangle/noise ignore the field).
  private double currentRelease = 0;        // ring-out rate after note-off
  private Effect currentEffect = Effect.NONE;  // ditto, for pitch modulation
  private int transpose = 0;                // semitones added to every pitch

  // frame the track re-enters when it wraps  0 loops the whole track.
  // Package-private on purpose: the synth stamps it onto all four tracks
  // from ChiptuneSong.getLoopStartFrames(), so a song can never give its
  // channels different loop points (they would drift apart within one wrap).
  private int loopStartFrame = 0;
  private int loopCursorCache = -1;         // note index at loopStartFrame
  private int loopCacheSize = -1;           // notes.size() when cached

  public Track withDefaults(double vol, double duty) {
    this.defaultVolume = vol;
    this.defaultDuty = duty;
    return this;
  }

  // shift every subsequently-added pitch by this many semitones (rests are
  // untouched). used to correct a whole track that was transcribed in the
  // wrong octave  e.g. a MIDI rip an octave too high.
  public Track withTranspose(int semitones) {
    this.transpose = semitones;
    return this;
  }

  public Track withDecay(double decay) {
    this.currentDecay = decay;
    return this;
  }

  // ring-out rate (decay-per-sec) applied to every subsequent note AFTER it is
  // released into a rest, so a sustained note fades out instead of being cut
  // dead. Default 0 is a hard cut (stops dead). A note fades over about
  // 60/release frames  e.g. withRelease(6) is a ~10-frame (0.17s) tail,
  // withRelease(12) is snappier. Reach for it on sustained melodic voices whose
  // note-offs sound chopped; leave it off for stabs and gated parts.
  public Track withRelease(double release) {
    this.currentRelease = Math.max(0, release);
    return this;
  }

  // change the volume applied to every subsequent addNotes (per-hit velocity
  // for drums, dynamic accents for melodic voices). mirrors withDecay.
  public Track withVolume(double vol) {
    this.defaultVolume = vol;
    return this;
  }

  // change the pulse duty applied to every subsequent addNotes. lets one track
  // switch timbre mid-stream (e.g. a borrowed pad voice using the fuller 0.5
  // duty instead of the thin lead duty). mirrors withVolume.
  public Track withDuty(double duty) {
    this.defaultDuty = duty;
    return this;
  }

  /* === pitch-modulation builders: apply to every subsequent addNotes(...),
     exactly like withDecay. They mutate the "current effect" the same way,
     so songs read top-to-bottom. === */

  public Track withArp(int... semis) {
    this.currentEffect = currentEffect.withArp(semis);
    return this;
  }

  public Track withArpSpeed(int framesPerStep) {
    this.currentEffect = currentEffect.withArpSpeed(framesPerStep);
    return this;
  }

  public Track withVibrato(double semis, double hz, int delayFrames) {
    this.currentEffect = currentEffect.withVibrato(semis, hz, delayFrames);
    return this;
  }

  public Track withSlide(int frames) {
    this.currentEffect = currentEffect.withSlide(frames);
    return this;
  }

  public Track withPitchEnv(double startSemis, int frames) {
    this.currentEffect = currentEffect.withPitchEnv(startSemis, frames);
    return this;
  }

  // constant fine-pitch detune (semitones) for every subsequent addNotes
  // the FamiTracker Pxx register resolved to a pitch offset. Persists like
  // withDuty/withVolume; pass 0 to re-center.
  public Track withDetune(double semis) {
    this.currentEffect = currentEffect.withDetune(semis);
    return this;
  }

  public Track withSwell() {
    this.currentEffect = currentEffect.withSwell();
    return this;
  }

  /** Drop all pitch modulation for subsequently added notes. */
  public Track withNoFx() {
    this.currentEffect = Effect.NONE;
    return this;
  }

  public Track add(Note n) {
    notes.add(n);
    return this;
  }

  /**
   * Shift every note ALREADY in this track by {@code semitones} (rests
   * untouched). Unlike {@link #withTranspose} (which only affects subsequent
   * addNotes), this rewrites what is already here  the natural knob in a
   * getter for dropping a whole voice an octave, e.g. a converter-generated
   * triangle that came out an octave high. Mutates in place.
   */
  public Track transposePitches(int semitones) {
    for (int i = 0; i < notes.size(); i++) {
      Note n = notes.get(i);
      if (n.midi >= 0) {
        notes.set(i, new Note(n.midi + semitones, n.durationFrames, n.volume,
                n.duty, n.decay, n.fx, n.release));
      }
    }
    return this;
  }

  /**
   * Shift only the notes that START within [{@code fromFrame}, {@code toFrame})
   * by {@code semitones}  a localized {@link #transposePitches(int)} for
   * fixing one passage (e.g. undoing an octave drop over a stretch where the
   * melody itself dips low and the dropped bass would collide with it). Frame
   * positions are measured from the top of this track. Mutates in place.
   */
  public Track transposePitches(int semitones, int fromFrame, int toFrame) {
    int at = 0;
    for (int i = 0; i < notes.size(); i++) {
      Note n = notes.get(i);
      if (n.midi >= 0 && at >= fromFrame && at < toFrame) {
        notes.set(i, new Note(n.midi + semitones, n.durationFrames, n.volume,
                n.duty, n.decay, n.fx, n.release));
      }
      at += n.durationFrames;
    }
    return this;
  }

  /**
   * Scale every note's volume by {@code factor} (rests untouched)  balance a
   * whole voice in the mix from a getter without touching each withVolume.
   * Mutates in place.
   */
  public Track scaleVolume(double factor) {
    for (int i = 0; i < notes.size(); i++) {
      Note n = notes.get(i);
      if (n.midi >= 0) {
        notes.set(i, new Note(n.midi, n.durationFrames, n.volume * factor,
                n.duty, n.decay, n.fx, n.release));
      }
    }
    return this;
  }

  /**
   * add notes as alternating (midi, duration) pairs. Use -1 for midi to encode
   * a rest.
   *
   * @author dylan
   * @param pitchesAndDurations alternating pitch, duration pairs
   * @return a list of Note objects in the form of a Track
   */
  public Track addNotes(int... pitchesAndDurations) {
    if (pitchesAndDurations.length % 2 != 0) {
      throw new IllegalArgumentException(
      "addNotes requires alternating pitch, duration pairs");
    }
    for (int i = 0; i < pitchesAndDurations.length; i += 2) {
      int midi = pitchesAndDurations[i];
      int dur = pitchesAndDurations[i + 1];
      if (midi >= 0) {
        midi += transpose;   // rests (-1) stay rests
      }
      notes.add(new Note(midi, dur, defaultVolume, defaultDuty,
              currentDecay, currentEffect, currentRelease));
    }
    return this;
  }
  
  /**
   * Add a register-log passage: each row is {pitch, frames, volume 0-15}.
   * This is the natural shape of NSF capture data, where the volume column
   * is part of the music (echo gates, painted envelopes, velocity layers) 
   * one row per register state instead of a withVolume line per change.
   * Volume 0 or a negative pitch is silence; the volume scale (volUnit,
   * typically songVolume / 15) converts hardware volume steps to amplitude.
   * The track's volume state is left at the last row's level.
   *
   * @param volUnit amplitude per hardware volume step (vol 0-15 * volUnit)
   * @param segs    rows of {pitch, frames, volume}
   * @return this track
   */
  public Track addSegs(double volUnit, int[][] segs) {
    for (int[] s : segs) {
      if (s.length != 3) {
        throw new IllegalArgumentException(
            "addSegs rows are {pitch, frames, volume}");
      }
      if (s[0] < 0 || s[2] == 0) {
        addNotes(-1, s[1]);
      } else {
        withVolume(s[2] * volUnit);
        addNotes(s[0], s[1]);
      }
    }
    return this;
  }

  /**
   * Add pulse register rows: {period, step, frames, volume, duty}. The values
   * are what a music driver writes to the 2A03. The period starts at
   * {@code period} and moves by {@code step} on every frame, so one row can
   * hold a whole slide or half a vibrato cycle. Volume is 0-15 and 0 is a
   * rest. Duty is the register value 0-3 (12.5%, 25%, 50%, 75%).
   *
   * These notes are tuned by the period, so withTranspose has no effect on
   * them. Rows do not fade, because the volume column is the envelope.
   *
   * @param volUnit amplitude per hardware volume step
   * @param rows    rows of {period, step, frames, volume, duty}
   * @return this track
   */
  public Track addRegs(double volUnit, int[][] rows) {
    for (int[] r : rows) {
      if (r.length != 5) {
        throw new IllegalArgumentException(
            "addRegs rows are {period, step, frames, volume, duty}");
      }
      if (r[3] == 0) {
        notes.add(Note.rest(r[2]));
      } else {
        int midi = (int) Math.round(Effect.midiOfPeriod(r[0]));
        notes.add(new Note(midi, r[2], r[3] * volUnit, DUTY[r[4]],
                ChiptuneSong.SOSTENUTO, Effect.NONE.withPeriod(r[0], r[1])));
      }
    }
    return this;
  }

  /**
   * Add triangle register rows: {period, step, frames}. This works like
   * {@link #addRegs}, but the triangle has no volume and no duty. Period 0 is
   * a rest.
   *
   * @param rows rows of {period, step, frames}
   * @return this track
   */
  public Track addTriRegs(int[][] rows) {
    for (int[] r : rows) {
      if (r.length != 3) {
        throw new IllegalArgumentException(
            "addTriRegs rows are {period, step, frames}");
      }
      if (r[0] == 0) {
        notes.add(Note.rest(r[2]));
      } else {
        // the triangle divides the clock by 32 and a pulse divides it by 16,
        // so this pulse period has the same pitch
        int pulsePeriod = 2 * (r[0] + 1) - 1;
        int midi = (int) Math.round(Effect.midiOfPeriod(pulsePeriod));
        notes.add(new Note(midi, r[2], 1.0, 0.5, ChiptuneSong.SOSTENUTO,
                Effect.NONE.withPeriod(pulsePeriod, 2 * r[1])));
      }
    }
    return this;
  }

  /**
   * Add sample channel rows: {sample, frames}. The sample is an index into
   * the song's getDmcSamples(), and -1 is a rest.
   *
   * @param rows rows of {sample, frames}
   * @return this track
   */
  public Track addSampleHits(int[][] rows) {
    for (int[] r : rows) {
      notes.add(r[0] < 0 ? Note.rest(r[1]) : new Note(r[0], r[1], 1.0, 0.5));
    }
    return this;
  }

  /**
   * Add noise register rows: {noise, frames, volume, envelope}. The noise
   * value is NZ0-NZ15, or NZS0-NZS15 for the metallic short mode. Volume is
   * 0-15 and 0 is a rest. Envelope 0 holds the volume. Envelope n uses the
   * chip's own fade, which drops one volume step every n / 240 seconds.
   *
   * @param volUnit amplitude per hardware volume step
   * @param rows    rows of {noise, frames, volume, envelope}
   * @return this track
   */
  public Track addNoiseRegs(double volUnit, int[][] rows) {
    for (int[] r : rows) {
      if (r.length != 4) {
        throw new IllegalArgumentException(
            "addNoiseRegs rows are {noise, frames, volume, envelope}");
      }
      if (r[2] == 0) {
        notes.add(Note.rest(r[1]));
      } else {
        double decay = r[3] == 0 ? ChiptuneSong.SOSTENUTO
                : 240.0 / (r[2] * r[3]);
        notes.add(new Note(r[0], r[1], r[2] * volUnit, 0.5, decay));
      }
    }
    return this;
  }

  /**
   * Add a chromatic run from one pitch to another (inclusive), each step
   * lasting the same number of frames  the tracker-driver "rip" that
   * sweeps into a target note. Direction follows the endpoints.
   *
   * @param from          first pitch of the run
   * @param to            last pitch of the run (inclusive)
   * @param framesPerStep duration of every step
   * @return this track
   */
  public Track addRun(int from, int to, int framesPerStep) {
    int step = (to >= from) ? 1 : -1;
    for (int p = from; p != to + step; p += step) {
      addNotes(p, framesPerStep);
    }
    return this;
  }

  /**
   * add notes from an existing track. append new notes to end of CO track
   *
   * @author dylan
   * @param anotherTrack another Track whose notes are appended to this Track
   * @return the new Track object with the parameter Track's notes at the end
   */
  public Track addNotes(Track anotherTrack) {
    for (Note note : anotherTrack.notes) {
      this.add(note);
    }
    return this;
  }

  /**
   * Total length of this track in frames  the sum of every note and rest.
   * The synth loops each channel's track independently, so all four tracks of
   * a song MUST sum to the same total or the channels drift apart from the
   * second loop onward. Songs (and the test runner) can check alignment
   * cheaply with this.
   *
   * @return total duration in frames
   */
  public int totalFrames() {
    int sum = 0;
    for (Note n : notes) {
      sum += n.durationFrames;
    }
    return sum;
  }

  /**
   * The David Wise echo: a copy of {@code src} delayed by {@code delayFrames},
   * with every note's volume scaled by {@code volScale} and re-voiced at
   * {@code duty} (thinner reads as "reflection" rather than "double"). This is
   * the second-pulse trick Wise (and the Follins) leaned on constantly: the
   * ear hears one melody with studio delay instead of two square waves.
   *
   * The result is exactly {@code src.totalFrames()} long  the delay is
   * prepended as a rest and the tail truncated to fit  so lending it to a
   * channel never breaks bar alignment. If the source's last phrase must echo
   * past its section boundary, the caller owns that splice.
   *
   * @param src         the track to echo (typically a lead section)
   * @param delayFrames echo delay; 2-3 sixteenths is the classic feel
   * @param volScale    multiplier applied to each note's volume
   * @param duty        pulse duty for the echo voice
   * @return a new same-length Track containing the delayed copy
   */
  public static Track echoOf(Track src, int delayFrames, double volScale,
                             double duty) {
    Track t = new Track();
    int budget = src.totalFrames();
    if (delayFrames > 0) {
      int d = Math.min(delayFrames, budget);
      t.add(Note.rest(d));
      budget -= d;
    }
    for (Note n : src.notes) {
      if (budget <= 0) {
        break;
      }
      int d = Math.min(n.durationFrames, budget);
      t.add(new Note(n.midi, d, n.volume * volScale, duty, n.decay, n.fx,
              n.release));
      budget -= d;
    }
    return t;
  }

  /**
   * Position this track as if it had just played {@code frame} frames from
   * the top, so playback resumes there seamlessly (the "pan" control). The
   * frame is wrapped into the track's length.
   *
   * The classic seek problem is state chase: you cannot simply start at the
   * next event, because a note that BEGAN before the target may still be
   * sounding there  starting at the next event replaces a sustain with
   * silence. Our Notes are self-contained (volume/duty/decay/fx baked in at
   * addNotes time), so the chase is one note of lookbehind: find the note
   * spanning the target and let the sequencer re-trigger it with its
   * mid-note position intact, plus the last real pitch before it so a
   * portamento slide keeps its glide origin.
   *
   * One honest approximation: the channel's volume-decay envelope restarts
   * from full rather than partially faded (exact for SUSTAINED notes and
   * the triangle, which has no envelope). All pitch effects  vibrato, arp,
   * swell, slide, pitch-env  resume exactly, because they are computed
   * from the elapsed counter this method restores.
   *
   * @param frame target position in frames, wrapped into [0, totalFrames)
   */
  public void seek(int frame) {
    reset();
    int total = totalFrames();
    if (total <= 0) {
      return;
    }
    frame = ((frame % total) + total) % total;
    int at = 0;
    double before = Double.NaN;      // last real pitch before the target
    for (int i = 0; i < notes.size(); ++i) {
      Note n = notes.get(i);
      int end = at + n.durationFrames;
      if (frame < end) {
        cursor = i;                  // next advance re-triggers this note...
        seekElapsed = frame - at;    // ...resuming this far into it
        prevMidi = before;           // chased slide origin
        return;
      }
      if (n.midi >= 0) {
        before = n.midi;
      }
      at = end;
    }
  }

  void reset() {
    cursor = 0;
    framesLeft = 0;
    cur = null;
    elapsed = 0;
    started = false;
    prevMidi = Double.NaN;
    glideFrom = Double.NaN;
    seekElapsed = 0;
  }

  void setLoopStart(int frame) {
    this.loopStartFrame = Math.max(0, frame);
    this.loopCursorCache = -1;
  }

  /** Loop re-entry point in frames; 0 = the whole track loops. */
  public int loopStartFrames() {
    return loopStartFrame;
  }

  /**
   * Note index the sequencer jumps to when the track wraps. Resolved from
   * {@link #loopStartFrame} by walking note boundaries; a point that lands
   * inside a note snaps FORWARD to the next boundary (build the head from
   * whole bars and the point is a boundary by construction). Cached  the
   * walk is O(notes) and a wrap happens once per loop.
   */
  int loopCursor() {
    if (loopStartFrame <= 0) {
      return 0;
    }
    if (loopCursorCache >= 0 && loopCacheSize == notes.size()) {
      return loopCursorCache;
    }
    int at = 0;
    int idx = 0;
    for (int i = 0; i < notes.size(); ++i) {
      if (at >= loopStartFrame) {
        idx = i;
        break;
      }
      at += notes.get(i).durationFrames;
    }
    loopCursorCache = idx;
    loopCacheSize = notes.size();
    return idx;
  }

}
