package chiptunesynth.music;

import chiptunesynth.songs.HumoresqueSong;

/**
 *
 * @author dylan
 */
public class HumoresqueMusicHandler extends ChiptuneMusicHandler {

  public HumoresqueMusicHandler() {
    super(new HumoresqueSong());
  }

  public HumoresqueMusicHandler(boolean pb, double vol, double speed) {
    this();

    setVolume(vol);
    setSpeed(speed);
    if (pb)
      startMusic();
  }

  @Override
  public String getMusicType() {
    return "Humoresque of a Little Dog - Mother";
  }

}
