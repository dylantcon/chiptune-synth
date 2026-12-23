package chiptunesynth.music;

import chiptunesynth.songs.MotherBattleSong;

/**
 *
 * @author dylan
 */
public class MotherBattleMusicHandler extends ChiptuneMusicHandler {

  public MotherBattleMusicHandler() {
    super(new MotherBattleSong());
  }

  public MotherBattleMusicHandler(boolean pb, double vol, double speed) {
    this();

    setVolume(vol);
    setSpeed(speed);
    if (pb)
      startMusic();
  }

  @Override
  public String getMusicType() {
    return "Battle with a Dangerous Foe - Mother";
  }

}
