package osm.mapnotes.preferences;

import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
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

import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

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
  final int PREF_ITEM_ID_EXPORT_NOTES = 1;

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
    itemList.add(new PreferenceItem(PREF_ITEM_ID_EXPORT_NOTES, getString(R.string.export_notes),
                                    null, R.drawable.export_notes));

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
    if (itemId == PREF_ITEM_ID_EXPORT_NOTES)
    {
      exportNotes();
    }
  }

  private void exportNotes()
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
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        String osmFileName = getString(R.string.export_file_name,
                                       LocalDateTime.now().format(formatter));

        OsmFileWriter exportFile = new OsmFileWriter();
        if (!exportFile.createNewFile(mPreferences.mDataPath + osmFileName))
        {
          // Error creating OSM file.
          toastString = getString(R.string.error_creating_export_file_zz, osmFileName) +
                        "(" + exportFile.getErrorString() + ")";
        }
        else
        {
          // Add nodes to OSM file.
          for (MarkerData data : markersData)
          {
            OsmNode node = new OsmNode(data.mId, data.mTimeStamp, data.mLat, data.mLon);
            node.addTag("name", StringUtils.flatString(data.mName));
            exportFile.addNode(node);
          }

          // Write OSM file.
          if (!exportFile.writeFile())
          {
            // Error while writing OSM file.
            toastString = getString(R.string.error_writing_to_export_file_zz, osmFileName) +
                          "(" + exportFile.getErrorString() + ")";
          }
          else if (!exportFile.close())
          {
            // Error while closing OSM file.
            toastString = getString(R.string.error_closing_export_file_zz, osmFileName) +
                          "(" + exportFile.getErrorString() + ")";
          }
          else
          {
            // Create ZIP file in Downloads system folder.
            String zipFileName = osmFileName.replace(".osm", ".zip");
            try
            {
              // Create input (OSM source file) stream.
              FileInputStream fis = new FileInputStream(mPreferences.mDataPath + osmFileName);

              // Create output (ZIP destination file) stream.
              String downloadDirName = Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS).getAbsolutePath();
              ZipOutputStream zos = new ZipOutputStream(
                new FileOutputStream(downloadDirName + "/" + zipFileName));

              // Add OSM file entry to ZIP file.
              zos.putNextEntry(new ZipEntry(osmFileName));

              // Transfer data from the OSM file to the ZIP file.
              int len;
              byte[] buf = new byte[1024];
              while((len = fis.read(buf)) > 0)
                zos.write(buf, 0, len);

              // Close ZIP file entry.
              zos.closeEntry();

              // Close ZIP file.
              zos.close();

              // ZIP file created OK.
              toastString = getString(R.string.exported_xx_map_notes_to_file_yy_in_download_dir,
                                      markersData.size(), zipFileName);
            }
            catch (FileNotFoundException e)
            {
              toastString = getString(R.string.error_zip_file_not_found, zipFileName) +
                            "(" + e.getMessage() + ")";
            }
            catch (IOException e)
            {
              toastString = getString(R.string.error_zip_io_exception, zipFileName) +
                            "(" + e.getMessage() + ")";
            }
            catch (IllegalArgumentException e)
            {
              toastString = getString(R.string.error_zip_illegal_argument) +
                            "(" + e.getMessage() + ")";
            }
          }
        }
      }
    }

    // Show toast.
    Toast.makeText(this, toastString, Toast.LENGTH_LONG).show();
  }
}
