package osm.mapnotes.preferences;

public class PreferenceItem
{
  public int mItemId;
  public String mTitle;
  public String mSubTitle;
  public int mIconId;

  public PreferenceItem(int itemId, String title, String subTitle, int iconId)
  {
    mItemId = itemId;
    mTitle = title;
    mSubTitle = subTitle;
    mIconId = iconId;
  }
}
