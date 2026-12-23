package chiptunesynth.tools;

import chiptunesynth.tools.NsfRegisterDump.Frame;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns one song of an NSF file into a ChiptuneSong class.
 *
 * Steps:
 * <pre>
 *   1. NsfRegisterDump plays the song and records the chip on every frame.
 *   2. The tool finds the loop. A loop is the shortest shift that makes the
 *      audible part of the recording equal to itself.
 *   3. It cuts the song into bars. Equal bars share one method.
 *   4. It writes each bar as register rows (see Track.addRegs). One row holds
 *      a whole pitch ramp, so slides and vibrato stay smooth and short.
 * </pre>
 * The part before the loop becomes the play-once head, rounded up to a bar.
 *
 * Usage: NsfSongWriter file.nsf song barFrames firstFrame ClassName out.java
 *
 * barFrames is the length of a bar. firstFrame is the frame of the first note,
 * and NsfRegisterDump shows both.
 */
public class NsfSongWriter {

  private static final int CAPTURE_FRAMES = 40000;
  private static final int MIN_LOOP = 300;
  private static final int MAX_LOOP = CAPTURE_FRAMES / 2 - 1000;
  private static final int LINE_WIDTH = 80;
  private static final int HEX_PER_LINE = 64;
  // the triangle is above 18 kHz at these periods. drivers use them as "off".
  private static final int TRIANGLE_SILENT = 2;
  // a change larger than this between two frames is a new note, not a slide
  private static final int MAX_SINGLE_STEP = 40;

  private final NsfRegisterDump nsf;
  private final Frame[] frames;
  private final int bar;
  private int head;
  private int loop;

  public static void main(String[] args) throws IOException {
    if (args.length != 6) {
      System.err.println("usage: NsfSongWriter file.nsf song barFrames "
          + "firstFrame ClassName out.java");
      return;
    }
    NsfRegisterDump nsf = new NsfRegisterDump(args[0]);
    Frame[] all = nsf.capture(Integer.parseInt(args[1]), CAPTURE_FRAMES);
    int first = Integer.parseInt(args[3]);
    NsfSongWriter w = new NsfSongWriter(nsf,
        Arrays.copyOfRange(all, first, all.length), Integer.parseInt(args[2]));
    Files.write(Paths.get(args[5]),
        w.write(args[4]).getBytes(StandardCharsets.UTF_8));
    System.out.println(args[4] + ": head " + w.head + " frames, loop " + w.loop
        + " frames (" + (double) w.loop / w.bar + " bars)");
  }

  NsfSongWriter(NsfRegisterDump nsf, Frame[] frames, int bar) {
    this.nsf = nsf;
    this.frames = frames;
    this.bar = bar;
    findLoop();
  }

  /* === WHAT CAN BE HEARD === */

  private static boolean triangleOn(Frame f) {
    return f.triOn && f.triPeriod > TRIANGLE_SILENT;
  }

  private static boolean sameSound(Frame a, Frame b) {
    for (int p = 0; p < 2; p++) {
      if (a.volume[p] != b.volume[p] || a.volume[p] > 0
          && (a.period[p] != b.period[p] || a.duty[p] != b.duty[p])) {
        return false;
      }
    }
    if (triangleOn(a) != triangleOn(b)
        || triangleOn(a) && a.triPeriod != b.triPeriod) {
      return false;
    }
    if (a.sampleKey() != b.sampleKey()) {
      return false;
    }
    return a.noiseVolume == b.noiseVolume && (a.noiseVolume == 0
        || a.noisePeriod == b.noisePeriod && a.noiseShort == b.noiseShort);
  }

  private void findLoop() {
    for (loop = MIN_LOOP; loop < MAX_LOOP; loop++) {
      int at = frames.length - loop;
      while (at > 0 && sameSound(frames[at - 1], frames[at - 1 + loop])) {
        at--;
      }
      // accept a loop only when at least one full pass repeats
      if (frames.length - loop - at >= Math.max(loop, frames.length / 3)) {
        head = (at + bar - 1) / bar * bar;
        return;
      }
    }
    throw new IllegalStateException("no loop found");
  }

  /* === ROWS === */

  private interface RowMaker {
    List<String> rows(int from, int to);
  }

  private static String row(Object... cells) {
    String s = Arrays.toString(cells);
    return "{" + s.substring(1, s.length() - 1) + "}";
  }

  private List<String> pulseRows(int p, int from, int to) {
    List<String> out = new ArrayList<>();
    for (int i = from, end; i < to; i = end) {
      end = i + 1;
      int volume = frames[i].volume[p];
      if (volume == 0) {
        while (end < to && frames[end].volume[p] == 0) {
          end++;
        }
        out.add(row(0, 0, end - i, 0, 0));
        continue;
      }
      int step = 0;
      if (samePulse(p, i, end, to)) {
        step = frames[end].period[p] - frames[i].period[p];
        boolean ramp = samePulse(p, i, i + 2, to)
            && frames[i + 2].period[p] - frames[end].period[p] == step;
        if (Math.abs(step) > MAX_SINGLE_STEP && !ramp) {
          step = 0;
        }
      }
      while (samePulse(p, i, end, to)
          && frames[end].period[p] - frames[end - 1].period[p] == step) {
        end++;
      }
      out.add(row(frames[i].period[p], step, end - i, volume,
          frames[i].duty[p]));
    }
    return out;
  }

  private boolean samePulse(int p, int a, int b, int limit) {
    return b < limit && frames[a].volume[p] == frames[b].volume[p]
        && frames[a].duty[p] == frames[b].duty[p];
  }

  private List<String> triangleRows(int from, int to) {
    List<String> out = new ArrayList<>();
    for (int i = from, end; i < to; i = end) {
      end = i + 1;
      if (!triangleOn(frames[i])) {
        while (end < to && !triangleOn(frames[end])) {
          end++;
        }
        out.add(row(0, 0, end - i));
        continue;
      }
      int step = 0;
      if (end < to && triangleOn(frames[end])) {
        step = frames[end].triPeriod - frames[i].triPeriod;
        boolean ramp = i + 2 < to && triangleOn(frames[i + 2])
            && frames[i + 2].triPeriod - frames[end].triPeriod == step;
        if (Math.abs(step) > MAX_SINGLE_STEP && !ramp) {
          step = 0;
        }
      }
      while (end < to && triangleOn(frames[end])
          && frames[end].triPeriod - frames[end - 1].triPeriod == step) {
        end++;
      }
      out.add(row(frames[i].triPeriod, step, end - i));
    }
    return out;
  }

  private List<String> noiseRows(int from, int to) {
    List<String> out = new ArrayList<>();
    for (int i = from, end; i < to; i = end) {
      end = i + 1;
      Frame f = frames[i];
      if (f.noiseVolume == 0) {
        while (end < to && frames[end].noiseVolume == 0) {
          end++;
        }
        out.add(row("R", end - i, 0, 0));
        continue;
      }
      String name = (f.noiseShort ? "NZS" : "NZ") + f.noisePeriod;
      if (f.noiseEnvelope >= 0 && f.noiseRestarts > 0) {
        // the chip fades this hit by itself, from volume 15
        while (end < to && frames[end].noiseVolume > 0
            && sameNoise(f, frames[end]) && frames[end].noiseRestarts == 0) {
          end++;
        }
        out.add(row(name, end - i, 15, f.noiseEnvelope + 1));
        continue;
      }
      while (end < to && frames[end].noiseVolume == f.noiseVolume
          && sameNoise(f, frames[end])) {
        end++;
      }
      out.add(row(name, end - i, f.noiseVolume, 0));
    }
    return out;
  }

  private static boolean sameNoise(Frame a, Frame b) {
    return a.noisePeriod == b.noisePeriod && a.noiseShort == b.noiseShort;
  }

  // the samples that the song uses, in order of appearance
  private Map<Long, Frame> samples() {
    Map<Long, Frame> found = new LinkedHashMap<>();
    for (int i = 0; i < head + loop; i++) {
      if (frames[i].sampleKey() != 0) {
        found.putIfAbsent(frames[i].sampleKey(), frames[i]);
      }
    }
    // some drivers set the level at the start but never play a sample
    if (found.values().stream().allMatch(f -> f.sampleStop)) {
      found.clear();
    }
    return found;
  }

  private List<String> sampleRows(List<Long> keys, int from, int to) {
    List<String> out = new ArrayList<>();
    for (int i = from, end; i < to; i = end) {
      end = i + 1;
      while (end < to && frames[end].sampleKey() == 0) {
        end++;
      }
      long key = frames[i].sampleKey();
      out.add(row(key == 0 ? "R" : keys.indexOf(key), end - i));
    }
    return out;
  }

  private void sampleChannel(StringBuilder s) {
    Map<Long, Frame> used = samples();
    if (used.isEmpty()) {
      return;
    }
    List<Long> keys = new ArrayList<>(used.keySet());
    channel(s, "SAMPLES (DMC)", "getSampleHits", "dmc", "addSampleHits(",
        (a, b) -> sampleRows(keys, a, b));
    s.append("  @Override\n  public DmcSample[] getDmcSamples() {\n"
        + "    return new DmcSample[] {\n");
    // samples can share a recording, so each recording is written only once
    Map<String, String> recordings = new LinkedHashMap<>();
    used.values().forEach(f -> {
      if (f.sampleStop) {
        s.append("      DmcSample.stopAt(").append(f.sampleLevel).append("),\n");
        return;
      }
      String hex = nsf.sampleHex(f.sampleStart, f.sampleLength);
      recordings.putIfAbsent(hex, "RECORDING_" + recordings.size());
      s.append("      new DmcSample(").append(f.sampleRate).append(", ")
          .append(f.sampleLevel).append(", ").append(recordings.get(hex))
          .append("),\n");
    });
    s.append("    };\n  }\n\n");
    recordings.forEach((hex, name) -> {
      s.append("  private static final String ").append(name).append(" =\n");
      for (int k = 0; k < hex.length(); k += HEX_PER_LINE) {
        int end = Math.min(hex.length(), k + HEX_PER_LINE);
        s.append(k == 0 ? "      \"" : "      + \"").append(hex, k, end)
            .append(end < hex.length() ? "\"\n" : "\";\n\n");
      }
    });
  }

  /* === JAVA OUTPUT === */

  private String write(String className) {
    StringBuilder s = new StringBuilder();
    s.append("package chiptunesynth.songs;\n\n"
        + "import chiptunesynth.ChiptuneSong;\n"
        + (samples().isEmpty() ? "" : "import chiptunesynth.DmcSample;\n")
        + "import chiptunesynth.Track;\n\n"
        + "/**\n * Generated by NsfSongWriter.\n */\n"
        + "public class " + className + " implements ChiptuneSong {\n\n"
        + "  private static final int BAR = " + bar + ";\n"
        + "  private static final int PLAY_ONCE_BARS = " + head / bar + ";\n\n"
        + "  // hardware volume (0-15) to amplitude\n"
        + "  private static final double PULSE_STEP = 1.0 / 15;\n"
        + "  private static final double NOISE_STEP = 1.0 / 15;\n\n"
        + "  @Override\n  public int getLoopStartFrames() {\n"
        + "    return PLAY_ONCE_BARS * BAR;\n  }\n\n");
    channel(s, "LEAD (pulse 1)", "getLead", "p1",
        "addRegs(PULSE_STEP, ", (a, b) -> pulseRows(0, a, b));
    channel(s, "HARMONY (pulse 2)", "getHarmony", "p2",
        "addRegs(PULSE_STEP, ", (a, b) -> pulseRows(1, a, b));
    channel(s, "BASS (triangle)", "getBass", "tri",
        "addTriRegs(", this::triangleRows);
    channel(s, "DRUMS (noise)", "getDrums", "noi",
        "addNoiseRegs(NOISE_STEP, ", this::noiseRows);
    sampleChannel(s);
    s.setLength(s.length() - 1);
    return s.append("}\n").toString();
  }

  private void channel(StringBuilder s, String title, String getter,
      String prefix, String adder, RowMaker maker) {
    Map<List<String>, String> methods = new LinkedHashMap<>();
    List<String> order = new ArrayList<>();
    int bars = (head + loop + bar - 1) / bar;
    for (int b = 0; b < bars; b++) {
      int to = Math.min((b + 1) * bar, head + loop);
      List<String> rows = maker.rows(b * bar, to);
      methods.putIfAbsent(rows, String.format("%sBar%02d", prefix, b));
      order.add(methods.get(rows));
    }
    s.append("  /* === ").append(title).append(" === */\n\n")
        .append("  @Override\n  public Track ").append(getter)
        .append("() {\n    Track t = new Track();\n");
    calls(s, order, adder);
    s.append("    return t;\n  }\n\n");
    methods.forEach((rows, name) -> {
      s.append("  private static int[][] ").append(name)
          .append("() {\n    return new int[][] {\n");
      wrap(s, rows);
      s.append("    };\n  }\n\n");
    });
  }

  // write the bar order, and fold repeated groups of bars into loops
  private static void calls(StringBuilder s, List<String> order, String adder) {
    boolean afterPlainBar = false;
    for (int i = 0; i < order.size();) {
      int size = 1;
      int times = 1;
      for (int g = 1; g <= (order.size() - i) / 2; g++) {
        int n = 1;
        while (i + (n + 1) * g <= order.size() && order.subList(i, i + g)
            .equals(order.subList(i + n * g, i + (n + 1) * g))) {
          n++;
        }
        if (n > 1 && n * g > size * times) {
          size = g;
          times = n;
        }
      }
      String indent = "    ";
      if (times > 1 || !afterPlainBar) {
        s.append("    // bar ").append(i).append('\n');
      }
      afterPlainBar = times == 1;
      if (times > 1) {
        s.append("    for (int i = 0; i < ").append(times)
            .append("; i++) {\n");
        indent = "      ";
      }
      int unit = times > 1 ? size : 1;
      for (int k = 0; k < unit; k++) {
        s.append(indent).append("t.").append(adder).append(order.get(i + k))
            .append("());\n");
      }
      if (times > 1) {
        s.append("    }\n");
      }
      i += unit * times;
    }
  }

  private static void wrap(StringBuilder s, List<String> rows) {
    StringBuilder line = new StringBuilder("     ");
    for (int i = 0; i < rows.size(); i++) {
      String cell = " " + rows.get(i) + (i < rows.size() - 1 ? "," : "");
      if (line.length() + cell.length() > LINE_WIDTH) {
        s.append(line).append('\n');
        line = new StringBuilder("     ");
      }
      line.append(cell);
    }
    s.append(line).append('\n');
  }
}
