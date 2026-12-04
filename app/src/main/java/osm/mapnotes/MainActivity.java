package osm.mapnotes;

import android.Manifest;
import android.app.ActionBar;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.osmdroid.api.IMapController;
import org.osmdroid.config.Configuration;
import org.osmdroid.events.DelayedMapListener;
import org.osmdroid.events.MapListener;
import org.osmdroid.events.ScrollEvent;
import org.osmdroid.events.ZoomEvent;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.views.overlay.compass.CompassOverlay;
import org.osmdroid.views.overlay.compass.InternalCompassOrientationProvider;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

import osm.mapnotes.gpx.GpxManager;
import osm.mapnotes.gui.GoToDialogFragment;
import osm.mapnotes.gui.MarkerDialogFragment;
import osm.mapnotes.keepright.KeepRightErrorData;
import osm.mapnotes.keepright.KeepRightErrorDataSet;
import osm.mapnotes.keepright.KeepRightErrorMarker;
import osm.mapnotes.keepright.KeepRightErrorsManager;
import osm.mapnotes.overlay.CrossHairOverlay;
import osm.mapnotes.overlay.DebugOverlay;
import osm.mapnotes.preferences.MainPreferencesActivity;
import osm.mapnotes.preferences.MapNotesPreferences;
import osm.mapnotes.preferences.TilePreferencesActivity;

import java.text.DateFormat;
import java.text.ParseException;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity
  implements GoToDialogFragment.OnGoToDialogListener,
             KeepRightErrorsManager.KeepRightErrorsManagerListener,
             LocationListener,
             MarkerDialogFragment.OnMarkerDialogListener,
             MyMarker.OnMyMarkerListener,
             Runnable,
             View.OnClickListener
{
  // OsmDroid objects.
  private MapView mMapView = null;
  private IMapController mMapController;

  MyLocationNewOverlay mLocationOverlay = null;

  CompassOverlay mCompassOverlay = null;

  CrossHairOverlay mCrossHairOverlay = null;
  DebugOverlay mDebugOverlay = null;

  private long mPreviousCancelTime = 0;

  private final static long CANCEL_TIMEOUT = 2000;

  private final static int TIMEOUT_1_SEC = 1000;

  private LocationManager mLocationManager = null;

  LocationStatus mLocationStatus = new LocationStatus();

  Location mLocation = null;

  KeepRightErrorsManager mErrorsManager = null;

  Drawable mMarkerIcon=null;

  final private static int REQUEST_CODE_LOCATION = 0;
  final private static int REQUEST_CODE_EXTERNAL_STORAGE = 1;
  final private static int REQUEST_CODE_PREFERENCES = 2;

  int mZoomLevel = 0;

  FloatingActionButton mFabPreferences;
  ViewGroup.MarginLayoutParams mFabPreferenceInitialMargins;

  FloatingActionButton mFabShowKeepRightErrors;
  ViewGroup.MarginLayoutParams mFabShowKeepRightErrorsInitialMargins;

  FloatingActionButton mFabGoTo;
  ViewGroup.MarginLayoutParams mFabGoToInitialMargins;

  FloatingActionButton mFabLocation;
  ViewGroup.MarginLayoutParams mFabLocationInitialMargins;

  FloatingActionButton mFabAddMarker;
  ViewGroup.MarginLayoutParams mFabAddMarkerInitialMargins;

  TextView mTextViewLog1 = null;
  TextView mTextViewLog2 = null;
  TextView mTextViewLog3 = null;

  private boolean mTick = true;

  private Bitmap grayLocationIcon = null;
  private Bitmap redLocationIcon = null;
  private Bitmap greenLocationIcon = null;

  private MapNotesPreferences mPreferences = null;

  final private static double DEFAULT_ANIMATE_TO_ZOOM = 16.0;

  final private static float BOUNDING_BOX_SCALE = (float)1.5;

  final private static int MIN_ERRORS_ZOOM_LEVEL = 16;

  // Map movement delay.
  final int MAP_LISTENER_DELAY = 500;

  private static boolean mFirstTime=true;

  GpxManager mGpxManager = new GpxManager();

  private MarkerDatabase mMarkerDatabase;

  private MapNotesApplication mApp = null;

  @Override
  protected void onCreate(Bundle savedInstanceState)
  {
    super.onCreate(savedInstanceState);

    // Enable edge to edge (for Android versions lower than Android 15).
    WindowCompat.enableEdgeToEdge(getWindow());

    mApp = (MapNotesApplication) getApplication();

    mMarkerDatabase = mApp.getMarkerDatabase();

    Context context = getApplicationContext();

    mPreferences = mApp.getPreferences();

    setContentView(R.layout.activity_main);

    ActionBar bar = getActionBar();
    if (bar != null)
      bar.hide();

    mMapView = findViewById(R.id.map);
    setMapTileSource();
    mMapView.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.ALWAYS);
    mMapView.setMultiTouchControls(true);

    // Add map listener with a delay between zoom/scroll updates.
    mMapView.addMapListener(new DelayedMapListener(new MapListener() {

      @Override
      public boolean onScroll(ScrollEvent event)
      {
        onScrollZoomChange();

        return false;
      }

      @Override
      public boolean onZoom(ZoomEvent event)
      {
        onScrollZoomChange();

        return false;
      }
    }, MAP_LISTENER_DELAY));

    mFabPreferences = findViewById(R.id.fab_preferences);
    mFabPreferences.setOnClickListener(this);

    mFabAddMarker = findViewById(R.id.fab_add_marker);
    mFabAddMarker.setOnClickListener(this);

    mFabShowKeepRightErrors = findViewById(R.id.fab_show_keepright_errors);
    mFabShowKeepRightErrors.setOnClickListener(this);

    mFabGoTo = findViewById(R.id.fab_goto);
    mFabGoTo.setOnClickListener(this);

    mFabLocation = findViewById(R.id.fab_location);
    mFabLocation.setOnClickListener(this);

    updateIcons();

    mTextViewLog1 = findViewById(R.id.textViewLog1);
    mTextViewLog2 = findViewById(R.id.textViewLog2);
    mTextViewLog3 = findViewById(R.id.textViewLog3);

    createLocationIcons(context);

    mMapController = mMapView.getController();
    mMapController.setZoom(mPreferences.mZoom);
    GeoPoint startPoint = new GeoPoint(mPreferences.mLat, mPreferences.mLon);
    mMapController.setCenter(startPoint);

    mLocationManager = null;

    if ((ActivityCompat.checkSelfPermission(this,
                                            Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) ||
                ActivityCompat.checkSelfPermission(this,
                        Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED)
    {
      mLocationStatus.setHasPermissions(false);

      // We don't have location permissions, so we have to request them.
      ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION},
                    REQUEST_CODE_LOCATION);
    }
    else
    {
      mLocationStatus.setHasPermissions(true);

      // We have location permissions, so we start to request location updates.
      requestLocationUpdates();
    }

    mLocationOverlay = new MyLocationNewOverlay(new GpsMyLocationProvider(context), mMapView);
    mLocationOverlay.enableMyLocation();
    mMapView.getOverlays().add(mLocationOverlay);

    mCompassOverlay = new CompassOverlay(context,
                                         new InternalCompassOrientationProvider(context), mMapView);
    mCompassOverlay.enableCompass();
    mMapView.getOverlays().add(this.mCompassOverlay);

    Bitmap bitmap = BitmapFactory.decodeResource(getResources(), R.drawable.osm_ic_center_map);

    mCrossHairOverlay = new CrossHairOverlay(bitmap);
    mMapView.getOverlays().add(mCrossHairOverlay);

    mDebugOverlay = new DebugOverlay(mLocationStatus);
    mDebugOverlay.setEnabled(mPreferences.mShowDebugOverlay);

    mMarkerIcon = getResources().getDrawable(android.R.drawable.btn_star_big_on);

    updateLocationStatus();

    if (mPreferences.mShowKeepRightErrors)
    {
      mErrorsManager = mApp.getKeepRightErrorManager();

      mErrorsManager.setListener(this);
    }
    else
      mErrorsManager = null;

    loadMarkers();

    openGpxFiles();

    openErrorDatabase();

    if (mPreferences.mShowDebugOverlay)
    {
      mTextViewLog1.setVisibility(View.VISIBLE);
      mTextViewLog2.setVisibility(View.VISIBLE);
      mTextViewLog3.setVisibility(View.VISIBLE);
    }
    else
    {
      mTextViewLog1.setVisibility(View.INVISIBLE);
      mTextViewLog2.setVisibility(View.INVISIBLE);
      mTextViewLog3.setVisibility(View.INVISIBLE);
    }

    if (mFirstTime)
    {
      mTextViewLog1.setText("First Time=true");

      mFirstTime = false;
    }
    else
      mTextViewLog1.setText("First Time=false");

    String toastText;

    toastText = "Markers database: ";

    if (mMarkerDatabase == null)
      toastText += "null" + "\n";
    else
      toastText += mMarkerDatabase.getLastErrorString() + "\n";

    toastText += "GpxManager: ";

    if (mGpxManager == null)
      toastText += "null";
    else
      toastText += mGpxManager.getLastErrorString();

    Toast.makeText(this, toastText, Toast.LENGTH_LONG).show();

    // Set callback for BackPressed.
    getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
      @Override
      public void handleOnBackPressed()
      {
        Log.w("MapNotes_destroy", "onBackPressed");

        long currentTime = System.currentTimeMillis();

        if ((currentTime - mPreviousCancelTime) > CANCEL_TIMEOUT)
        {
          Toast.makeText(getApplicationContext(), R.string.press_again_back,
                         Toast.LENGTH_SHORT).show();

          mPreviousCancelTime = currentTime;
        }
        else
        {
          // Pressed back button twice.
          Log.w("MapNotes_destroy", "onBackPressed twice");

          // Close activity.
          closeActivity();

          setEnabled(false);
          getOnBackPressedDispatcher().onBackPressed();
        }
      }
    });

    registerFabMargins();
    adjustWindowInsets(context);
  }

  private void registerFabMargins()
  {
    mFabPreferenceInitialMargins =
      (ViewGroup.MarginLayoutParams) mFabPreferences.getLayoutParams();
    mFabShowKeepRightErrorsInitialMargins =
      (ViewGroup.MarginLayoutParams) mFabShowKeepRightErrors.getLayoutParams();
    mFabGoToInitialMargins =
      (ViewGroup.MarginLayoutParams) mFabGoTo.getLayoutParams();
    mFabLocationInitialMargins =
      (ViewGroup.MarginLayoutParams) mFabLocation.getLayoutParams();
    mFabAddMarkerInitialMargins =
      (ViewGroup.MarginLayoutParams) mFabAddMarker.getLayoutParams();
  }

  private void adjustWindowInsets(Context context)
  {
    // Check window insets to prevent controls being placed under status or control bars.
    ViewCompat.setOnApplyWindowInsetsListener(mMapView, (v, windowInsets) -> {

      // Get window insets.
      Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());

      // Apply the insets as a margin to the top and bottom controls.
      ViewGroup.MarginLayoutParams mlp;

      float scale = context.getResources().getDisplayMetrics().density;

      // Apply top margin to Preference FAB (Floating Action Button).
      mlp = (ViewGroup.MarginLayoutParams) mFabPreferences.getLayoutParams();
      mlp.topMargin = mFabPreferenceInitialMargins.topMargin + insets.top;
      mFabPreferences.setLayoutParams(mlp);

      // Apply bottom margin to Add Marker FAB (Floating Action Button).
      mlp = (ViewGroup.MarginLayoutParams) mFabAddMarker.getLayoutParams();
      mlp.bottomMargin = mFabAddMarkerInitialMargins.bottomMargin + insets.bottom;
      mFabAddMarker.setLayoutParams(mlp);

      // Apply bottom margin to ShowKeepRightErrors FAB (Floating Action Button).
      mlp = (ViewGroup.MarginLayoutParams) mFabShowKeepRightErrors.getLayoutParams();
      mlp.bottomMargin = mFabShowKeepRightErrorsInitialMargins.bottomMargin + insets.bottom;
      mFabShowKeepRightErrors.setLayoutParams(mlp);

      // Apply bottom margin to GoTo FAB (Floating Action Button).
      mlp = (ViewGroup.MarginLayoutParams) mFabGoTo.getLayoutParams();
      mlp.bottomMargin = mFabGoToInitialMargins.bottomMargin + insets.bottom;
      mFabGoTo.setLayoutParams(mlp);

      // Apply bottom margin to Location FAB (Floating Action Button).
      mlp = (ViewGroup.MarginLayoutParams) mFabLocation.getLayoutParams();
      mlp.bottomMargin = mFabLocationInitialMargins.bottomMargin + insets.bottom;
      mFabLocation.setLayoutParams(mlp);

      // Apply top margin to Compass control.
      mCompassOverlay.setCompassCenter(35, 35 + insets.top / scale);

      // Apply bottom margin to Zoom control.
      mMapView.getZoomController().getDisplay().setAdditionalPixelMargins(0, 0, 0, insets.bottom);

      // Return CONSUMED so window insets are not passed down to descendant views.
      return WindowInsetsCompat.CONSUMED;
    });
  }

  private void updateIcons()
  {
    int drawableId;

    if (mPreferences.mShowKeepRightErrors)
      drawableId = android.R.drawable.radiobutton_on_background;
    else
      drawableId = android.R.drawable.radiobutton_off_background;

    //mImageViewShowKeepRightErrors.setImageDrawable(getDrawable(drawableId));
    mFabShowKeepRightErrors.setImageDrawable(getDrawable(drawableId));
  }

  private void loadMarkers()
  {
    mMarkerDatabase = mApp.getMarkerDatabase();

    if (!mMarkerDatabase.isOpen())
    {
      // Marker database is closed. Let's try to open it.
      if (!mMarkerDatabase.openOrCreate(mPreferences.mMarkerDatabasePath))
      {
        String text = "Error opening marker database";

        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
      }
    }

    List<MyMarker> markers = mMarkerDatabase.loadMarkers(mMapView, this, mMarkerIcon);

    if (markers != null)
    {
      // Map database is ok.
      mMarkerDatabase.setLastErrorString(getString(R.string.loaded) + " " + markers.size() +
                                         " " + getString(R.string.markers) + "...");

      Iterator<MyMarker> iter = markers.iterator();

      while (iter.hasNext())
      {
        MyMarker marker = iter.next();

        mMapView.getOverlays().add(marker);
      }
    }

    //Toast.makeText(this, text, Toast.LENGTH_LONG).show();
  }

  private void openGpxFiles()
  {
    mGpxManager.readFiles(mPreferences);

    mMapView.getOverlayManager().addAll(mGpxManager.getPolylines());
  }

  private void openErrorDatabase()
  {
    mErrorsManager = mApp.getKeepRightErrorManager();

    if (mErrorsManager == null)
      return;

    mErrorsManager.setListener(this);

    if (!mErrorsManager.databaseIsOpen())
    {
      // Open database

      if (!mErrorsManager.openErrorDatabase(this))
      {
        mApp.logWarning("Error opening KeepRight Error Database");
      }
    }

    String msgString;

    msgString = mErrorsManager.mLastErrorString;

    if (mPreferences.mShowDebugOverlay)
      mTextViewLog1.setText(msgString);
    else
    {
      mTextViewLog1.setVisibility(View.INVISIBLE);
      mTextViewLog2.setVisibility(View.INVISIBLE);
      mTextViewLog3.setVisibility(View.INVISIBLE);
    }
  }

  public void onRequestPermissionsResult(int requestCode,
                                         @NonNull String[] permissions,
                                         @NonNull int[] grantResults)
  {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults);

    if (requestCode == REQUEST_CODE_LOCATION)
    {
      for (int i = 0; i < grantResults.length; i++)
      {
        if (grantResults[i] != PackageManager.PERMISSION_GRANTED)
        {
          mLocationStatus.setHasPermissions(false);
          updateLocationStatus();
          return;
        }
      }

      mLocationStatus.setHasPermissions(true);
      requestLocationUpdates();
    }
    else if (requestCode == REQUEST_CODE_EXTERNAL_STORAGE)
    {
      if ((grantResults.length==1) && grantResults[0]==PackageManager.PERMISSION_GRANTED)
      {
        loadMarkers();

        openErrorDatabase();
      }
    }
  }

  private void requestLocationUpdates()
  {
    mLocationManager = (LocationManager) this.getSystemService(Context.LOCATION_SERVICE);

    mLocationStatus.setProviderEnabled(
      mLocationManager.isProviderEnabled(LocationManager.GPS_PROVIDER));

    try
    {
      mLocationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 1, this);

      mLocationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000, 1, this);
    }
    catch (SecurityException e)
    {
      mLocationStatus.setHasPermissions(false);

      updateLocationStatus();

      Toast.makeText(this, "Error en requestLocationUpdates", Toast.LENGTH_LONG).show();
    }
  }

  private void closeActivity()
  {
    if (mErrorsManager != null)
    {
      mErrorsManager.setListener(null);
      mErrorsManager = null;
    }

    if (mPreferences != null)
    {
      mPreferences.mLon = (float) mMapView.getMapCenter().getLongitude();
      mPreferences.mLat = (float) mMapView.getMapCenter().getLatitude();
      mPreferences.mZoom = (float) mMapView.getZoomLevelDouble();
    }

    mApp.closeApp();
  }

  @Override
  public void onLocationChanged(@NonNull Location location)
  {
    mLocation = location;

    updateLocationStatus();

    mFabLocation.setImageBitmap(mTick? redLocationIcon : grayLocationIcon);

    mTick = !mTick;
  }

  @Override
  public void onStatusChanged(String s, int i, Bundle bundle)
  {
    mLocationStatus.setStatus(i);
    mLocationStatus.setNumSats(33);

    /*
    String text = "Provider: " + s;

    switch (i)
    {
      case LocationProvider.OUT_OF_SERVICE:
        text += ", OUT_OF_SERVICE";
        break;

      case LocationProvider.AVAILABLE:
        text += ", AVAILABLE";
        break;

      case LocationProvider.TEMPORARILY_UNAVAILABLE:
        text += ", TEMP_UNAVAILABLE";
        break;

      default:
        text += ", UNKNOWN";
        break;
    }

    int sats = (int)bundle.get("satellites");

    text += ", Sats: " + sats;

    Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    */

    updateLocationStatus();
  }

  @Override
  public void onProviderEnabled(String s)
  {
    mLocationStatus.setProviderEnabled(true);

    updateLocationStatus();
  }

  @Override
  public void onProviderDisabled(String s)
  {
    mLocationStatus.setProviderEnabled(false);

    updateLocationStatus();
  }

  private void updateLocationStatus()
  {
    mMapView.invalidate();
  }

  @Override
  public void run()
  {
    mFabLocation.setImageBitmap(mTick? redLocationIcon : grayLocationIcon);

    mTick = !mTick;
  }

  void createLocationIcons(Context ctx)
  {
    grayLocationIcon = BitmapFactory.decodeResource(ctx.getResources(),
                                                    R.drawable.ic_menu_mylocation);

    float[] redValues = new float[] {
                1, 1, 1, 1, 0,
                0, 1, 0, 0, 0,
                0, 0, 1, 0, 0,
                0, 0, 0, 1, 0 };

    ColorMatrixColorFilter redFilter = new ColorMatrixColorFilter(new ColorMatrix(redValues));

    Paint paint = new Paint();
    paint.setColorFilter(redFilter);

    redLocationIcon = Bitmap.createBitmap(grayLocationIcon).copy(Bitmap.Config.ARGB_8888, true);

    Canvas redCanvas = new Canvas(redLocationIcon);
    redCanvas.drawBitmap(grayLocationIcon, 0, 0, paint);

    greenLocationIcon = Bitmap.createBitmap(grayLocationIcon).copy(Bitmap.Config.ARGB_8888, true);

    float[] greenValues = new float[] {
                1, 0, 0, 0, 0,
                1, 1, 1, 1, 0,
                0, 0, 1, 0, 0,
                0, 0, 0, 1, 0 };

    ColorMatrixColorFilter greenFilter = new ColorMatrixColorFilter(new ColorMatrix(greenValues));

    paint.setColorFilter(greenFilter);

    Canvas greenCanvas = new Canvas(greenLocationIcon);
    greenCanvas.drawBitmap(grayLocationIcon, 0, 0, paint);
  }

  @Override
  public void onClick(View view)
  {
    if (view == mFabLocation)
    {
      if (mLocation == null)
        return;

      GeoPoint centerPoint = new GeoPoint(mLocation.getLatitude(), mLocation.getLongitude());

      mMapController.animateTo(centerPoint);
    }
    else if (view == mFabPreferences)
    {
      Intent intent = new Intent(this, MainPreferencesActivity.class);
      startActivityForResult(intent, REQUEST_CODE_PREFERENCES);
    }
    else if (view == mFabAddMarker)
    {
      GeoPoint center = (GeoPoint) mMapView.getMapCenter();

      MarkerDialogFragment fragment = new MarkerDialogFragment();

      fragment.mIsNewMarker = true;
      fragment.mLon = center.getLongitude();
      fragment.mLat = center.getLatitude();
      fragment.mName = "";

      Date d = new Date(System.currentTimeMillis());
      //fragment.mTimeStamp=d.toString();

      DateFormat df = DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.LONG, Locale.ENGLISH);
      fragment.mTimeStamp = df.format(d);

      fragment.show(getSupportFragmentManager(), getString(R.string.dialog_marker));
    }
    else if (view == mFabGoTo)
    {
      GoToDialogFragment fragment = new GoToDialogFragment();

      fragment.show(getSupportFragmentManager(), getString(R.string.dialog_go_to));
    }
    else if (view == mFabShowKeepRightErrors)
    {
      // Reverse show KeepRight errors flag.
      mPreferences.mShowKeepRightErrors = !mPreferences.mShowKeepRightErrors;

      // Update icon.
      updateIcons();

      // Simulate an scroll or zoom change to update KeepRight errors.
      onScrollZoomChange();
    }
  }

  @Override
  protected void onPause()
  {
    super.onPause();

    if (mPreferences != null)
    {
      mPreferences.mLon = (float) mMapView.getMapCenter().getLongitude();
      mPreferences.mLat = (float) mMapView.getMapCenter().getLatitude();
      mPreferences.mZoom = (float) mMapView.getZoomLevelDouble();
    }

    /*
    SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
    Configuration.getInstance().save(this, prefs);
    */

    mMapView.onPause();
  }

  @Override
  protected void onResume()
  {
    super.onResume();

    mDebugOverlay.setEnabled(mPreferences.mShowDebugOverlay);

    setMapTileSource();

    /*
    SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
    Configuration.getInstance().load(this, PreferenceManager.getDefaultSharedPreferences(this));
    */

    mMapController.setZoom(mPreferences.mZoom);
    GeoPoint startPoint = new GeoPoint(mPreferences.mLat, mPreferences.mLon);
    mMapController.setCenter(startPoint);

    mMapView.onResume();
  }

  void setMapTileSource()
  {
    OnlineTileSourceBase tileSource;

    switch (mPreferences.mTileSource)
    {
      case MapNotesPreferences.TILE_SOURCE_MAPNIK:
        tileSource = TileSourceFactory.MAPNIK;
        break;

      case MapNotesPreferences.TILE_SOURCE_HIKEBIKEMAP:
        tileSource = TileSourceFactory.HIKEBIKEMAP;
        break;

      case MapNotesPreferences.TILE_SOURCE_PUBLIC_TRANSPORT:
        tileSource = TileSourceFactory.PUBLIC_TRANSPORT;
        break;

      case MapNotesPreferences.TILE_SOURCE_USGS_MAP:
        tileSource = TileSourceFactory.USGS_SAT;
        break;

      case MapNotesPreferences.TILE_SOURCE_USGS_TOPO:
        tileSource = TileSourceFactory.USGS_TOPO;
        break;

      case MapNotesPreferences.TILE_SOURCE_OPEN_TOPO:
        tileSource = TileSourceFactory.OpenTopo;
        break;

      default:
        mPreferences.mTileSource = MapNotesPreferences.TILE_SOURCE_MAPNIK;
        tileSource = TileSourceFactory.MAPNIK;
        break;
    }

    String userAgent = BuildConfig.APPLICATION_ID;

    Configuration.getInstance().setUserAgentValue(userAgent);

    mMapView.setTileSource(tileSource);
  }

  @Override
  public void onNewMarker(Bundle markerDataBundle)
  {
    MyMarker marker = new MyMarker(mMapView, this);

    GeoPoint center = new GeoPoint(markerDataBundle.getDouble(MarkerDialogFragment.KEY_LAT),
                                   markerDataBundle.getDouble(MarkerDialogFragment.KEY_LON));

    marker.setPosition(center);
    marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
    marker.setIcon(mMarkerIcon);
    marker.setDraggable(false);
    marker.setTitle(markerDataBundle.getString(MarkerDialogFragment.KEY_NAME));
    marker.setId(markerDataBundle.getString(MarkerDialogFragment.KEY_TIME_STAMP));

    if (!mMarkerDatabase.addMarker(marker))
      Toast.makeText(this, "MapDatabase.addMarker() error: " + mMarkerDatabase.getLastErrorString(),
                     Toast.LENGTH_LONG).show();
    else
    {
      mMapView.getOverlays().add(0, marker);

      Toast.makeText(this, getString(R.string.marker_added_), Toast.LENGTH_LONG).show();
    }
  }

  @Override
  public void onDeleteMarker(String markerTimeStamp)
  {
    // First, search marker.

    boolean markerFound = false;

    List<Overlay> overlays = mMapView.getOverlays();

    Iterator<Overlay> iterator = overlays.iterator();

    String toastMessage = "Unknown error";

    while (iterator.hasNext())
    {
      Overlay overlay = iterator.next();

      if (overlay instanceof MyMarker)
      {
        MyMarker marker = (MyMarker) overlay;

        if (marker.getId().compareTo(markerTimeStamp) == 0)
        {
          markerFound = true;

          if (overlays.contains(marker))
          {
            marker.closeInfoWindow();

            overlays.remove(marker);

            if (!mMarkerDatabase.deleteMarker(marker))
              toastMessage = "MapDatabase.deleteMarker() error_circle: " +
                             mMarkerDatabase.getLastErrorString();
            else
              toastMessage = getString(R.string.marker_deleted_);
          }
          else
            toastMessage = "Cannot delete marker !!";

          break;
        }
      }
    }

    if (!markerFound)
      toastMessage = "MapDatabase.deleteMarker() error_circle. Marker not found";

    Toast.makeText(this, toastMessage, Toast.LENGTH_LONG).show();
  }

  @Override
  public void onUpdateMarker(Bundle markerDataBundle)
  {
    String timeStamp = markerDataBundle.getString(MarkerDialogFragment.KEY_TIME_STAMP);

    // First, search marker.
    boolean markerFound = false;

    List<Overlay> overlays = mMapView.getOverlays();

    Iterator<Overlay> iterator = overlays.iterator();

    while (iterator.hasNext())
    {
      Overlay overlay = iterator.next();

      if (overlay instanceof MyMarker)
      {
        MyMarker marker = (MyMarker) overlay;

        if (marker.getId().compareTo(timeStamp) == 0)
        {
          markerFound = true;

          marker.setTitle(markerDataBundle.getString(MarkerDialogFragment.KEY_NAME));

          marker.closeInfoWindow();

          if (!mMarkerDatabase.updateMarker(marker))
          {
            Toast.makeText(this, "MapDatabase.updateMarker() error_circle: " +
                                 mMarkerDatabase.getLastErrorString(), Toast.LENGTH_LONG).show();
          }
          else
          {
            Toast.makeText(this, getString(R.string.marker_updated_), Toast.LENGTH_LONG).show();
          }

          break;
        }
      }
    }

    if (!markerFound)
    {
      Toast.makeText(this, "MapDatabase.updateMarker() error_circle. Marker not found",
                     Toast.LENGTH_LONG).show();
    }
  }

  @Override
  public void onLongPress(MyMarker marker)
  {
    List<Overlay> overlays = mMapView.getOverlays();

    if (overlays.contains(marker))
    {
      MarkerDialogFragment fragment = new MarkerDialogFragment();

      fragment.mIsNewMarker = false;
      fragment.mLon = marker.getPosition().getLongitude();
      fragment.mLat = marker.getPosition().getLatitude();
      fragment.mName = marker.getTitle();
      fragment.mTimeStamp = marker.getId();

      fragment.show(getSupportFragmentManager(), getString(R.string.dialog_marker));
    }
  }

  protected void onActivityResult(int requestCode, int resultCode, Intent data)
  {
    super.onActivityResult(requestCode, resultCode, data);

    if (requestCode == REQUEST_CODE_PREFERENCES)
    {
      if (resultCode == TilePreferencesActivity.RESULT_CLEAR_TILE_CACHE)
        clearTileCache();
    }
  }

  public void clearTileCache()
  {
    mMapView.getTileProvider().clearTileCache();

    Toast.makeText(this, R.string.tile_cache_cleared, Toast.LENGTH_LONG).show();
  }

  @Override
  public void onGoToOldestMarker()
  {
    goToMarker(true);
  }

  @Override
  public void onGoToNewestMarker()
  {
    goToMarker(false);
  }

  private void goToMarker(boolean oldest)
  {
    List<Overlay> overlays = mMapView.getOverlays();

    MyMarker selMarker = null;
    Date selDate = null;

    DateFormat df = DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.LONG,
                                                   Locale.ENGLISH);

    Iterator<Overlay> iterator = overlays.iterator();

    while (iterator.hasNext())
    {
      Overlay overlay = iterator.next();

      if (overlay instanceof MyMarker)
      {
        MyMarker marker = (MyMarker) overlay;

        if (selMarker==null)
        {
          selMarker = marker;

          try
          {
            selDate = df.parse(selMarker.getId());
          }
          catch (ParseException e)
          {
            selDate = null;

            Toast.makeText(this, "DateTime parse error_circle", Toast.LENGTH_LONG).show();

            mMapController.animateTo(selMarker.getPosition());

            return;
          }
        }
        else
        {
          String id = marker.getId();

          Date date = null;

          try
          {
            date = df.parse(id);
          }
          catch (ParseException e)
          {
            date = null;

            Toast.makeText(this, "DateTime parse error_circle", Toast.LENGTH_LONG).show();

            mMapController.animateTo(marker.getPosition());

            return;
          }

          if ((selDate==null) || (date==null))
          {
            Toast.makeText(this, "Dates are null", Toast.LENGTH_LONG).show();

            return;
          }

          if (oldest)
          {
            if (date.before(selDate))
            {
              selMarker = marker;
              selDate = date;
            }
          }
          else
          {
            if (date.after(selDate))
            {
              selMarker = marker;
              selDate = date;
            }
          }
        }
      }
    }

    if (selMarker == null)
    {
      Toast.makeText(this, R.string.there_are_no_markers, Toast.LENGTH_LONG).show();
      return;
    }

    Toast.makeText(this, getString(R.string.go_to_marker_) + "\n" +
                        "<" + selMarker.getTitle() + ">\n" +
                        "[" + DateFormat.getDateInstance().format(selDate) + "]",
                        Toast.LENGTH_LONG).show();

    mMapController.animateTo(selMarker.getPosition(), DEFAULT_ANIMATE_TO_ZOOM, null);
  }

  private void onScrollZoomChange()
  {
    // Get actual zoom level.
    mZoomLevel = (int)Math.round(mMapView.getZoomLevelDouble());

    if (!mPreferences.mShowKeepRightErrors)
    {
      // We don't have to show KeepRight errors.
      // Delete all KeepRight errors in MapView.
      deleteAllKeepRightErrors();

      return;
    }

    if (mErrorsManager == null)
    {
      // Error manager is null. Return.
      return;
    }

    if (mZoomLevel < MIN_ERRORS_ZOOM_LEVEL)
    {
      // Zoom level is too low.
      // Remove all errors from map.
      deleteAllKeepRightErrors();

      reportCacheData("");
    }
    else
    {
      // Zoom level is close enough to show errors.

      // Delete all errors out of map bounds.
      deleteKeepRightErrorsOutOfBounds();

      // Get actual map bounds
      BoundingBox mapBounds = mMapView.getBoundingBox();

      // Request KeepRight errors to manager.
      mErrorsManager.getErrors(mapBounds);
    }

    // Get current overlay count.
    int count = mMapView.getOverlays().size();

    // Display number of overlays in debug text view.
    mTextViewLog3.setText("Number of overlays: " + count);
  }

  @Override
  public void reportCacheData(String data)
  {
    String zoomString = "Z" + mZoomLevel + " - ";

     mTextViewLog2.setText(zoomString + " " + data);
  }

  @Override
  public void reportDatabaseMsg(String msg)
  {
    mTextViewLog1.setText(msg);
  }

  @Override
  public void onDataSet(KeepRightErrorDataSet dataSet)
  {
    if (!mPreferences.mShowKeepRightErrors)
      return;

    if (mZoomLevel < MIN_ERRORS_ZOOM_LEVEL)
      return;

    if (!dataSet.containsData())
    {
      // Set does not contain data.
      return;
    }

    BoundingBox bbox = mMapView.getBoundingBox().increaseByScale(BOUNDING_BOX_SCALE);

    Iterator<KeepRightErrorData> iterator = dataSet.getData().iterator();

    while (iterator.hasNext())
    {
      KeepRightErrorData errorData = iterator.next();

      if (!bbox.contains(errorData.mPosition))
        continue;

      if (errorAlreadyExists(errorData.mErrorId))
        continue;

      KeepRightErrorMarker errorMarker = new KeepRightErrorMarker(mMapView, errorData);

      errorMarker.selectIcon(getResources());

      mMapView.getOverlays().add(errorMarker);
    }

    int count = mMapView.getOverlays().size();

    mTextViewLog3.setText("Number of overlays: " + count);
  }

  private boolean errorAlreadyExists(String error_id)
  {
    List<Overlay> overlays = mMapView.getOverlays();

    Iterator<Overlay> iter = overlays.iterator();

    while (iter.hasNext())
    {
      Overlay overlay = iter.next();

      if (overlay instanceof KeepRightErrorMarker)
      {
        KeepRightErrorMarker error = (KeepRightErrorMarker)overlay;

        if (error.getId().compareTo(error_id)==0)
          return true;
      }
    }

    return false;
  }

  private void deleteAllKeepRightErrors()
  {
    List<Overlay> overlays = mMapView.getOverlays();

    Iterator<Overlay> iter = overlays.iterator();

    while (iter.hasNext())
    {
      Overlay overlay = iter.next();

      if (overlay instanceof KeepRightErrorMarker)
      {
        overlays.remove(overlay);
      }
    }
  }

  private void deleteKeepRightErrorsOutOfBounds()
  {
    BoundingBox bbox = mMapView.getBoundingBox().increaseByScale(BOUNDING_BOX_SCALE);

    List<Overlay> overlays = mMapView.getOverlays();

    Iterator<Overlay> iter = overlays.iterator();

    while (iter.hasNext())
    {
      Overlay overlay = iter.next();

      if (overlay instanceof KeepRightErrorMarker)
      {
        KeepRightErrorMarker error = (KeepRightErrorMarker)overlay;

        if (!bbox.contains(error.getPosition()))
        {
          overlays.remove(overlay);
        }
      }
    }
  }
}
