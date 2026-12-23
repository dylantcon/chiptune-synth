package chiptunesynth.music;

import chiptunesynth.songs.SiliusStage2Song;

/**
 *
 * @author dylan
 */
public class SiliusStage2MusicHandler extends ChiptuneMusicHandler {

  public SiliusStage2MusicHandler() {
    super(new SiliusStage2Song());
  }

  public SiliusStage2MusicHandler(boolean pb, double vol, double speed) {
    this();

    setVolume(vol);
    setSpeed(speed);
    if (pb)
      startMusic();
  }

  @Override
  public String getMusicType() {
    return "Stage 2 - Journey to Silius";
  }

}
