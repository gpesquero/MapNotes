package osm.mapnotes.preferences;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import osm.mapnotes.MapNotesApplication;
import osm.mapnotes.MarkerDatabase;
import osm.mapnotes.MarkerDatabase.MarkerData;
import osm.mapnotes.R;
import osm.mapnotes.keepright.KeepRightErrorsPreferencesActivity;
import osm.mapnotes.osm.OsmFileWriter;
import osm.mapnotes.osm.OsmNode;
import osm.mapnotes.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class MainPreferencesActivity extends AppCompatActivity
  implements View.OnClickListener,
             PreferenceItemClickedListener
{
  MapNotesApplication mApp;

  MapNotesPreferences mPreferences;

  Button mButtonTilePreferences;
  Button mButtonKeepRightErrorsPreferences;
  Button mButtonDebugPreferences;

  PreferenceRecyclerView mRecyclerViewMarkers;
  PreferenceRecyclerView mRecyclerViewVersion;

  final int PREF_ITEM_ID_NONE = 0;
  final int PREF_ITEM_ID_EXPORT_MARKERS = 1;

  @Override
  protected void onCreate(Bundle savedInstanceState)
  {
    super.onCreate(savedInstanceState);

    setContentView(R.layout.activity_main_preferences);

    mApp = (MapNotesApplication) getApplication();

    mPreferences = mApp.getPreferences();

    mButtonTilePreferences = findViewById(R.id.buttonTilePreferences);
    mButtonTilePreferences.setOnClickListener(this);

    mButtonKeepRightErrorsPreferences = findViewById(R.id.buttonKeepRightErrorsPreferences);
    mButtonKeepRightErrorsPreferences.setOnClickListener(this);

    mButtonDebugPreferences = findViewById(R.id.buttonDebugPreferences);
    mButtonDebugPreferences.setOnClickListener(this);

    // Notes preference list.
    List<PreferenceItem> itemList = new ArrayList<>();
    itemList.add(new PreferenceItem(PREF_ITEM_ID_EXPORT_MARKERS, getString(R.string.export_markers),
                                    null, android.R.drawable.ic_menu_share));

    mRecyclerViewMarkers = findViewById(R.id.recyclerViewMarkers);
    mRecyclerViewMarkers.init(this, itemList, this);

    // Version preference list.
    itemList = new ArrayList<>();
    itemList.add(new PreferenceItem(PREF_ITEM_ID_NONE, getString(R.string.version),
                                    mApp.getAppVersion(), android.R.drawable.ic_dialog_info));

    mRecyclerViewVersion = findViewById(R.id.recyclerViewVersion);
    mRecyclerViewVersion.init(this, itemList, this);

    // Check window insets.
    ViewCompat.setOnApplyWindowInsetsListener(mButtonTilePreferences,
      (v, windowInsets) -> {

        // Get window insets.
        Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());

        ViewGroup.MarginLayoutParams mlp;
        mlp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
        mlp.topMargin += insets.top;
        v.setLayoutParams(mlp);

        return WindowInsetsCompat.CONSUMED;
    });
  }

  @Override
  public void onClick(View view)
  {
    if (view == mButtonTilePreferences)
    {
      Intent intent = new Intent(this, TilePreferencesActivity.class);
      startActivity(intent);
    }
    else if (view == mButtonKeepRightErrorsPreferences)
    {
      Intent intent = new Intent(this, KeepRightErrorsPreferencesActivity.class);
      startActivity(intent);
    }
    else if (view == mButtonDebugPreferences)
    {
      Intent intent = new Intent(this, DebugPreferencesActivity.class);
      startActivity(intent);
    }
  }

  @Override
  public void onPreferenceItemClicked(int itemId)
  {
    if (itemId == PREF_ITEM_ID_EXPORT_MARKERS)
    {
      String toastString;

      MarkerDatabase markerDatabase = mApp.getMarkerDatabase();

      if (markerDatabase == null || !markerDatabase.isOpen())
        toastString = getString(R.string.error_marker_database_is_not_open);
      else
      {
        List<MarkerData> markersData = markerDatabase.getMarkersData();

        if (markersData == null)
          toastString = getString(R.string.error_getting_map_markers);
        else
        {
          DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
          String fileName = "export_" + LocalDateTime.now().format(formatter) + ".osm";

          OsmFileWriter exportFile = new OsmFileWriter();
          if (!exportFile.createNewFile(mPreferences.mDataPath + fileName))
          {
            toastString = getString(R.string.error_creating_export_file_zz, fileName) +
                          "(" + exportFile.getErrorString() + ")";
          }
          else
          {
            // Add nodes.
            for (MarkerData data : markersData)
            {
              OsmNode node = new OsmNode(data.mId, data.mTimeStamp, data.mLat, data.mLon);
              node.addTag("name", StringUtils.flatString(data.mName));
              exportFile.addNode(node);
            }

            // Write file.
            if (!exportFile.writeFile())
            {
              toastString = getString(R.string.error_writing_to_export_file_zz, fileName) +
                            "(" + exportFile.getErrorString() + ")";
            }
            else if (!exportFile.close())
            {
              toastString = getString(R.string.error_closing_export_file_zz, fileName) +
                            "(" + exportFile.getErrorString() + ")";
            }
            else
            {
              toastString = getString(R.string.exported_xx_map_markers_to_file_zz,
                                      markersData.size(), fileName);
            }
          }
        }
      }

      Toast.makeText(this, toastString, Toast.LENGTH_LONG).show();
    }
  }
}
