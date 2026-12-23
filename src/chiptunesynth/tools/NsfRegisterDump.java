package chiptunesynth.tools;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Runs an NSF file and prints what the music driver writes to the sound chip.
 *
 * An NSF is not a recording. It is the original 6502 machine code of a game's
 * music driver, plus the song data. The file gives two addresses: "init"
 * selects a song, and "play" must be called about 60 times per second. This
 * tool emulates the CPU, makes those calls, and captures the APU registers
 * ($4000-$4015). The result is exact, because it is the same data the real
 * chip received.
 *
 * Output: one line per frame, comma separated.
 * <pre>
 *   frame,
 *   p1 period, p1 volume, p1 duty, p1 phase resets,
 *   p2 period, p2 volume, p2 duty, p2 phase resets,
 *   triangle period, triangle on (0/1),
 *   noise period index (0-15), noise volume, noise short mode (0/1),
 *   DMC writes, other hardware units used (S = sweep, E = envelope)
 * </pre>
 * A pulse plays at CPU / (16 * (period + 1)) Hz and a triangle at
 * CPU / (32 * (period + 1)) Hz. Volume 0 means the channel is silent.
 *
 * Limits: no expansion chips and no illegal opcodes. The tool stops with an
 * error when a file needs one of them, so the output is never silently wrong.
 *
 * Usage: NsfRegisterDump file.nsf song(1-based) frames
 */
public class NsfRegisterDump {

  private static final int HEADER_SIZE = 0x80;
  private static final int RETURN_ADDRESS = 0x5FF0;   // unused by NSF code
  private static final int MAX_STEPS_PER_CALL = 2_000_000;

  /* === CPU STATE === */
  private final int[] mem = new int[0x10000];
  private int a, x, y, sp, pc;
  private boolean c, z, i, d, v, n;

  /* === FILE STATE === */
  private byte[] file;
  private int songs, loadAddr, initAddr, playAddr;
  private boolean banked;

  /* === APU CAPTURE === */
  private final int[] apu = new int[0x18];
  private final int[] resets = new int[2];
  private int dmcWrites;

  public static void main(String[] args) throws IOException {
    if (args.length != 3) {
      System.err.println("usage: NsfRegisterDump file.nsf song frames");
      return;
    }
    new NsfRegisterDump(args[0]).dump(Integer.parseInt(args[1]),
        Integer.parseInt(args[2]), System.out);
  }

  public NsfRegisterDump(String path) throws IOException {
    file = Files.readAllBytes(Paths.get(path));
    if (file.length <= HEADER_SIZE || file[0] != 'N' || file[1] != 'E'
        || file[2] != 'S' || file[3] != 'M') {
      throw new IOException("not an NSF file: " + path);
    }
    if (file[0x7B] != 0) {
      throw new IOException("NSF uses an expansion chip: " + file[0x7B]);
    }
    songs = file[6] & 0xFF;
    loadAddr = word(8);
    initAddr = word(10);
    playAddr = word(12);
    for (int k = 0x70; k < 0x78; k++) {
      banked |= file[k] != 0;
    }
  }

  private int word(int at) {
    return (file[at] & 0xFF) | (file[at + 1] & 0xFF) << 8;
  }

  /** Play one song from the start and print one line per frame. */
  public void dump(int song, int frames, PrintStream out) {
    if (song < 1 || song > songs) {
      throw new IllegalArgumentException("song must be 1.." + songs);
    }
    reset();
    a = song - 1;
    x = 0;                                 // NTSC
    call(initAddr);
    out.println("frame,p1per,p1vol,p1duty,p1rst,p2per,p2vol,p2duty,p2rst,"
        + "triper,trion,noiper,noivol,noishort,dmc,units");
    for (int f = 0; f < frames; f++) {
      resets[0] = resets[1] = dmcWrites = 0;
      call(playAddr);
      out.println(f + "," + pulse(0) + "," + pulse(1) + "," + triangle()
          + "," + noise() + "," + dmcWrites + "," + units());
    }
  }

  private void reset() {
    java.util.Arrays.fill(mem, 0);
    java.util.Arrays.fill(apu, 0);
    if (banked) {
      for (int slot = 0; slot < 8; slot++) {
        mapBank(slot, file[0x70 + slot] & 0xFF);
      }
    } else {
      for (int k = HEADER_SIZE; k < file.length; k++) {
        int at = loadAddr + k - HEADER_SIZE;
        if (at <= 0xFFFF) {
          mem[at] = file[k] & 0xFF;
        }
      }
    }
    apu[0x15] = 0x0F;
    sp = 0xFF;
  }

  // copy a 4 KB bank of the file into one of the 8 slots from $8000
  private void mapBank(int slot, int bank) {
    int from = HEADER_SIZE + bank * 0x1000 - (loadAddr & 0x0FFF);
    for (int k = 0; k < 0x1000; k++) {
      int at = from + k;
      mem[0x8000 + slot * 0x1000 + k] =
          at >= HEADER_SIZE && at < file.length ? file[at] & 0xFF : 0;
    }
  }

  /* === APU VIEW === */

  private boolean enabled(int channel) {
    return (apu[0x15] >> channel & 1) != 0;
  }

  private String pulse(int k) {
    int r = 4 * k;
    int period = apu[r + 2] | (apu[r + 3] & 7) << 8;
    // the hardware mutes a pulse when its period is below 8
    int volume = enabled(k) && period >= 8 ? apu[r] & 15 : 0;
    return period + "," + volume + "," + (apu[r] >> 6) + "," + resets[k];
  }

  private String triangle() {
    int period = apu[0x0A] | (apu[0x0B] & 7) << 8;
    boolean on = enabled(2) && (apu[0x08] & 0x7F) != 0;
    return period + "," + (on ? 1 : 0);
  }

  private String noise() {
    return (apu[0x0E] & 15) + "," + (enabled(3) ? apu[0x0C] & 15 : 0) + ","
        + (apu[0x0E] >> 7);
  }

  private String units() {
    String s = "";
    for (int k = 0; k < 2; k++) {
      s += (apu[4 * k + 1] & 0x80) != 0 && (apu[4 * k + 1] & 7) != 0 ? "S" : "";
      s += (apu[4 * k] & 0x10) == 0 ? "E" : "";
    }
    return s + ((apu[0x0C] & 0x10) == 0 ? "E" : "");
  }

  /* === MEMORY === */

  private int read(int at) {
    at &= 0xFFFF;
    if (at < 0x2000) {
      return mem[at & 0x7FF];
    }
    return at == 0x4015 ? apu[0x15] : mem[at];
  }

  private void write(int at, int val) {
    at &= 0xFFFF;
    if (at < 0x2000) {
      mem[at & 0x7FF] = val;
    } else if (at >= 0x4000 && at <= 0x4017) {
      apu[at - 0x4000] = val;
      if (at == 0x4003 || at == 0x4007) {
        resets[(at - 0x4000) / 4]++;
      }
      if (at >= 0x4010 && at <= 0x4013) {
        dmcWrites++;
      }
    } else if (banked && at >= 0x5FF8 && at <= 0x5FFF) {
      mapBank(at - 0x5FF8, val);
    } else if (at >= 0x6000 && at < 0x8000) {
      mem[at] = val;
    }
  }

  private int read16(int at) {
    return read(at) | read(at + 1) << 8;
  }

  // zero page pointers wrap inside the zero page
  private int readZp16(int at) {
    return read(at & 0xFF) | read(at + 1 & 0xFF) << 8;
  }

  private void push(int val) {
    mem[0x100 + sp] = val;
    sp = sp - 1 & 0xFF;
  }

  private int pull() {
    sp = sp + 1 & 0xFF;
    return mem[0x100 + sp];
  }

  /* === CPU === */

  private void call(int address) {
    push(RETURN_ADDRESS - 1 >> 8);
    push(RETURN_ADDRESS - 1 & 0xFF);
    pc = address;
    for (int k = 0; pc != RETURN_ADDRESS; k++) {
      if (k > MAX_STEPS_PER_CALL) {
        throw new IllegalStateException("driver call did not return");
      }
      step();
    }
  }

  private int fetch() {
    int val = read(pc);
    pc = pc + 1 & 0xFFFF;
    return val;
  }

  private int fetch16() {
    int lo = fetch();
    return lo | fetch() << 8;
  }

  // Effective address for the regular opcode grid. The three middle bits of
  // an opcode select the addressing mode.
  private int address(int op) {
    int mode = op >> 2 & 7;
    int group = op & 3;
    boolean useY = group == 2 && ((op & 0xC0) == 0x80);   // STX, LDX
    switch (mode) {
      case 0:
        if (group == 1) {
          return readZp16(fetch() + x);
        }
        pc = pc + 1 & 0xFFFF;
        return pc - 1 & 0xFFFF;                           // immediate
      case 1:
        return fetch();
      case 2:
        pc = pc + 1 & 0xFFFF;
        return pc - 1 & 0xFFFF;                           // immediate
      case 3:
        return fetch16();
      case 4:
        return readZp16(fetch()) + y & 0xFFFF;
      case 5:
        return fetch() + (useY ? y : x) & 0xFF;
      case 6:
        return fetch16() + y & 0xFFFF;
      default:
        return fetch16() + (useY ? y : x) & 0xFFFF;
    }
  }

  private int nz(int val) {
    val &= 0xFF;
    z = val == 0;
    n = val > 127;
    return val;
  }

  private void compare(int reg, int val) {
    c = reg >= val;
    nz(reg - val);
  }

  // the 2A03 has no decimal mode, so the D flag is stored but not used
  private void add(int val) {
    int sum = a + val + (c ? 1 : 0);
    v = (~(a ^ val) & (a ^ sum) & 0x80) != 0;
    c = sum > 0xFF;
    a = nz(sum);
  }

  private int flags() {
    return (c ? 1 : 0) | (z ? 2 : 0) | (i ? 4 : 0) | (d ? 8 : 0) | 0x30
        | (v ? 64 : 0) | (n ? 128 : 0);
  }

  private void setFlags(int p) {
    c = (p & 1) != 0;
    z = (p & 2) != 0;
    i = (p & 4) != 0;
    d = (p & 8) != 0;
    v = (p & 64) != 0;
    n = (p & 128) != 0;
  }

  private void branch(boolean taken) {
    int offset = (byte) fetch();
    if (taken) {
      pc = pc + offset & 0xFFFF;
    }
  }

  // ASL, ROL, LSR, ROR, selected by the top bits of the opcode
  private int shift(int op, int val) {
    boolean carryIn = c && (op & 0x20) != 0;
    if ((op & 0x40) == 0) {
      c = (val & 0x80) != 0;
      return nz(val << 1 | (carryIn ? 1 : 0));
    }
    c = (val & 1) != 0;
    return nz(val >> 1 | (carryIn ? 0x80 : 0));
  }

  private void step() {
    int at = pc;
    int op = fetch();
    int addr;
    switch (op) {
      case 0x20: addr = fetch16(); push(pc - 1 >> 8 & 0xFF);
                 push(pc - 1 & 0xFF); pc = addr; return;
      case 0x60: addr = pull(); pc = (addr | pull() << 8) + 1 & 0xFFFF; return;
      case 0x40: setFlags(pull()); addr = pull(); pc = addr | pull() << 8; return;
      case 0x4C: pc = fetch16(); return;
      case 0x6C: addr = fetch16();                 // hardware page wrap bug
                 pc = read(addr) | read(addr & 0xFF00 | addr + 1 & 0xFF) << 8;
                 return;
      case 0x10: branch(!n); return;
      case 0x30: branch(n); return;
      case 0x50: branch(!v); return;
      case 0x70: branch(v); return;
      case 0x90: branch(!c); return;
      case 0xB0: branch(c); return;
      case 0xD0: branch(!z); return;
      case 0xF0: branch(z); return;
      case 0x08: push(flags()); return;
      case 0x28: setFlags(pull()); return;
      case 0x48: push(a); return;
      case 0x68: a = nz(pull()); return;
      case 0x18: c = false; return;
      case 0x38: c = true; return;
      case 0x58: i = false; return;
      case 0x78: i = true; return;
      case 0xB8: v = false; return;
      case 0xD8: d = false; return;
      case 0xF8: d = true; return;
      case 0x88: y = nz(y - 1); return;
      case 0xC8: y = nz(y + 1); return;
      case 0xCA: x = nz(x - 1); return;
      case 0xE8: x = nz(x + 1); return;
      case 0x8A: a = nz(x); return;
      case 0x98: a = nz(y); return;
      case 0xA8: y = nz(a); return;
      case 0xAA: x = nz(a); return;
      case 0xBA: x = nz(sp); return;
      case 0x9A: sp = x; return;
      case 0xEA: return;
      case 0x0A: case 0x2A: case 0x4A: case 0x6A: a = shift(op, a); return;
      case 0x24: case 0x2C: {
        int val = read(address(op));
        z = (a & val) == 0;
        n = (val & 0x80) != 0;
        v = (val & 0x40) != 0;
        return;
      }
      case 0x84: case 0x94: case 0x8C: write(address(op), y); return;
      case 0x86: case 0x96: case 0x8E: write(address(op), x); return;
      case 0xA0: case 0xA4: case 0xB4: case 0xAC: case 0xBC:
        y = nz(read(address(op))); return;
      case 0xA2: case 0xA6: case 0xB6: case 0xAE: case 0xBE:
        x = nz(read(address(op))); return;
      case 0xC0: case 0xC4: case 0xCC: compare(y, read(address(op))); return;
      case 0xE0: case 0xE4: case 0xEC: compare(x, read(address(op))); return;
      default: break;
    }
    if ((op & 3) == 1 && op != 0x89) {
      addr = address(op);
      switch (op >> 5) {
        case 0: a = nz(a | read(addr)); return;
        case 1: a = nz(a & read(addr)); return;
        case 2: a = nz(a ^ read(addr)); return;
        case 3: add(read(addr)); return;
        case 4: write(addr, a); return;
        case 5: a = nz(read(addr)); return;
        case 6: compare(a, read(addr)); return;
        default: add(read(addr) ^ 0xFF); return;
      }
    }
    boolean memoryMode = (op & 4) != 0;            // zp, abs, zp+x, abs+x
    if ((op & 3) == 2 && memoryMode) {
      addr = address(op);
      if (op >= 0xC0) {                            // DEC, INC
        write(addr, nz(read(addr) + (op < 0xE0 ? -1 : 1)));
        return;
      }
      if (op < 0x80) {
        write(addr, shift(op, read(addr)));
        return;
      }
    }
    throw new IllegalStateException(
        String.format("unsupported opcode $%02X at $%04X", op, at));
  }
}
