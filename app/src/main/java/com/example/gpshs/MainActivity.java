package com.example.gpshs;

import static java.lang.String.format;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ConfigurationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.preference.PreferenceManager;
import android.provider.MediaStore;
import android.telephony.SmsManager;
import android.util.Log;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapListener;
import org.osmdroid.events.ScrollEvent;
import org.osmdroid.events.ZoomEvent;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.OutputStream;
import java.security.Permission;

public class MainActivity extends AppCompatActivity implements LocationListener{

    private static String TAG = "HS_GPS";
    private static final int MY_PERMISSION_ACCESS_FINE_LOCATION = 1;
    private static final int MY_PERMISSION_ACCESS_COARSE_LOCATION = 10;
    private static final int MY_PERMISSION_NETWORK_STATE = 1000;
    private static final int MY_PERMISSION_INTERNET = 10000;
    private static final int MY_PERMISSION_SEND_SMS = 100000;

    private TextView bestprovider;
    private TextView longitude;
    private TextView latitude;
    private TextView archivalData;
    private LocationManager locationManager;
    private Criteria criteria;
    private Location location;
    private String bp;
    private int amount;
    private Toolbar toolbar;
    private EditText editText;
    private String odbiorca;
    private Button wyslijsms;
    private MapView osm;
    private MapController mapController;

    SwipeRefreshLayout swipeRefreshLayout;
    private TextView text_network;
    private TextView text_gps;

    @SuppressLint("MissingInflatedId")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        swipeRefreshLayout = findViewById(R.id.main);
        text_network = findViewById(R.id.text_network);
        text_gps = findViewById(R.id.text_gps);
        editText = findViewById(R.id.numertel);
        wyslijsms = findViewById(R.id.send);
        swipeRefreshLayout.setOnRefreshListener(() ->{
            swipeRefreshLayout.setRefreshing(false);
            checkConnection();
            mapLoaded();
        });
        swipeRefreshLayout.setColorSchemeColors(Color.YELLOW);

        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        wyslijsms.setOnClickListener(view -> {
            wyslijSms();
        });

        bestprovider = findViewById(R.id.bestprovider);
        longitude = findViewById(R.id.longitude);
        latitude = findViewById(R.id.latitude);
        archivalData = findViewById(R.id.archival_data);

        criteria = new Criteria();
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        bp = locationManager.getBestProvider(criteria, true);

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED || ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED || ActivityCompat.checkSelfPermission(this, Manifest.permission.INTERNET) != PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION}, MY_PERMISSION_ACCESS_FINE_LOCATION);
            requestPermissions(new String[] {Manifest.permission.ACCESS_COARSE_LOCATION}, MY_PERMISSION_ACCESS_COARSE_LOCATION);
            requestPermissions(new String[] {Manifest.permission.INTERNET}, MY_PERMISSION_INTERNET);
        }
        checkConnection();
        mapLoaded();
    }

    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu, menu);
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if(id == R.id.zapisz){
            saveToGallery();
        } else if (id ==R.id.wyslij) {
            shareLocation();
        }
        return super.onOptionsItemSelected(item);
    }

    @SuppressLint("NewApi")
    public void checkConnection(){
        boolean connection = isNetworkAvailable();
        if(connection){
            text_network.setText("Internet connected");
            text_network.setTextColor(Color.GREEN);
        }else{
            text_network.setText("no Internet");
            text_network.setTextColor(Color.RED);
        }

        if (locationManager.isLocationEnabled() && locationManager.isProviderEnabled(bp)) {
            text_gps.setText("gps enabled");
            text_gps.setTextColor(Color.GREEN);
        } else {
            text_gps.setText("no gps");
            text_gps.setTextColor(Color.RED);
        }
    }

    public void mapLoaded(){
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this, Manifest.permission.INTERNET) != PackageManager.PERMISSION_GRANTED) {
            Log.d(TAG, "Couldn't load map");
            return;
        }
        location = locationManager.getLastKnownLocation(bp);
        if(location != null){
            osm = findViewById(R.id.osm);
            Context context = getApplicationContext();
            Configuration.getInstance().load(context, PreferenceManager.getDefaultSharedPreferences(context));
            osm.setTileSource(TileSourceFactory.MAPNIK);
            osm.setBuiltInZoomControls(true);
            osm.setMultiTouchControls(true);

            mapController = (MapController) osm.getController();
            mapController.setZoom(12);

            GeoPoint geoPoint = new GeoPoint(location.getLatitude(), location.getLongitude());

            mapController.setCenter(geoPoint);
            mapController.animateTo(geoPoint);

            addMarkerToMap(geoPoint);

            osm.setMapListener(new MapListener() {
                @Override
                public boolean onScroll(ScrollEvent event) {
                    return false;
                }

                @Override
                public boolean onZoom(ZoomEvent event) {
                    return false;
                }
            });

            bestprovider.setText("Best provider:" + bp);
            longitude.setText("Longitude:" + location.getLongitude());
            latitude.setText("Latitude:" + location.getLatitude());
            archivalData.setText("Measurments readings:\n\n"  + location.getLongitude() + " " + location.getLatitude() + "\n");
            Log.d("GPSA", bp+" "+location.getLongitude()+" "+location.getLatitude());

            locationManager.requestLocationUpdates(
                    ""+bp,
                    500,
                    0.5f,
                    this
            );
        }
        else{
            longitude.setText("Longitude: ");
            latitude.setText("Latitude:");
            text_gps.setText("No gps");
            text_gps.setTextColor(Color.RED);
        }
    }

    public void addMarkerToMap(GeoPoint center){
        Marker marker = new Marker(osm);
        marker.setPosition(center);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setIcon(getResources().getDrawable(R.drawable.outline_location_on_24));
        osm.getOverlays().clear();
        osm.getOverlays().add(marker);
        osm.invalidate();
        marker.setTitle("Position");
    }

    public boolean isNetworkAvailable() {
        ConnectivityManager connectivity
                = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo activeNetworkInfo = connectivity != null ? connectivity.getActiveNetworkInfo() : null;
        return activeNetworkInfo != null && activeNetworkInfo.isConnected();
    }

    public void wyslijSms(){
        if(ActivityCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[] {Manifest.permission.SEND_SMS}, MY_PERMISSION_SEND_SMS);
            Log.d(TAG, "No sms permission");
            return;
        }
        odbiorca = String.valueOf(editText.getText());
        if (odbiorca.isEmpty()) {
            Toast.makeText(this, "Podaj numer telefonu", Toast.LENGTH_SHORT).show();
            Log.d(TAG, "Brak podanego numeru");
            return;
        }

        if(location != null){
            SmsManager smsManager = SmsManager.getDefault();
            smsManager.sendTextMessage(odbiorca, null, format("%s : %s", location.getLongitude(), location.getLatitude()), null, null);
            Toast.makeText(this, "Wysłano SMS", Toast.LENGTH_SHORT).show();
            Log.v(TAG, "Wysłano SMS");
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if(requestCode == MY_PERMISSION_ACCESS_FINE_LOCATION){
            if(permissions[0].equals(Manifest.permission.ACCESS_FINE_LOCATION) && grantResults[0] == PackageManager.PERMISSION_GRANTED){
                Log.d("GPSA", "uprawnienia" + requestCode + " " + permissions[0] + grantResults[0]);
                Log.d(TAG, "Permission FINE_LOCATION granted");
                Toast.makeText(this, "Permission FINE_LOCATION granted", Toast.LENGTH_SHORT).show();
                this.recreate();
            } else{
                Log.d(TAG, "Permission FINE_LOCATION dienied");
                Toast.makeText(this, "Permission FINE_LOCATION denied", Toast.LENGTH_SHORT).show();
            }
        } else if( requestCode == MY_PERMISSION_ACCESS_COARSE_LOCATION){
            if(permissions[0].equals(Manifest.permission.ACCESS_COARSE_LOCATION) && grantResults[0] == PackageManager.PERMISSION_GRANTED){
                Log.d("GPSA", "uprawnienia" + requestCode + " " + permissions[0] + grantResults[0]);
                Log.d(TAG, "Permission COARSE_LOCATION granted");
                Toast.makeText(this, "Permission COARSE_LOCATION granted", Toast.LENGTH_SHORT).show();
                this.recreate();
            } else{
                Log.d(TAG, "Permission COARSE_LOCATION dienied");
                Toast.makeText(this, "Permission COARSE_LOCATION denied", Toast.LENGTH_SHORT).show();
            }

        } else if( requestCode == MY_PERMISSION_INTERNET){
            if(permissions[0].equals(Manifest.permission.INTERNET) && grantResults[0] == PackageManager.PERMISSION_GRANTED){
                Log.d("GPSA", "uprawnienia" + requestCode + " " + permissions[0] + grantResults[0]);
                Log.d(TAG, "Permission INTERNET granted");
                Toast.makeText(this, "Permission INTERNET granted", Toast.LENGTH_SHORT).show();
                this.recreate();
            } else{
                Log.d(TAG, "Permission INTERNET dienied");
                Toast.makeText(this, "Permission INTERNET denied", Toast.LENGTH_SHORT).show();
            }
        } else if( requestCode == MY_PERMISSION_SEND_SMS){
            if(permissions[0].equals(Manifest.permission.SEND_SMS) && grantResults[0] == PackageManager.PERMISSION_GRANTED){
                Log.d("GPSA", "uprawnienia" + requestCode + " " + permissions[0] + grantResults[0]);
                Log.d(TAG, "Permission SEND_SMS granted");
                Toast.makeText(this, "Permission SEND_SMS granted", Toast.LENGTH_SHORT).show();
                this.recreate();
            } else{
                Log.d(TAG, "Permission SEND_SMS dienied");
                Toast.makeText(this, "Permission SEND_SMS denied", Toast.LENGTH_SHORT).show();
            }

        }
    }

    @Override
    public void onLocationChanged(@NonNull Location location) {
        bp = locationManager.getBestProvider(criteria, true);
        if(ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED){
            location = locationManager.getLastKnownLocation(bp);
            bestprovider.setText("Najlepszy provider: " + bp);
            longitude.setText("Longitude:" + location.getLongitude());
            latitude.setText("Latitude:" + location.getLatitude());
            archivalData.setText(archivalData.getText() + " " + location.getLongitude() + " " + location.getLatitude() + "\n");
            amount += 1;
        }
    }

    public void saveToGallery(){
        osm.setDrawingCacheEnabled(true);
        Bitmap mapBitmap = Bitmap.createBitmap(osm.getDrawingCache());
        osm.setDrawingCacheEnabled(false);

        try {

            String fileName = "mapa_" + System.currentTimeMillis() + ".png";
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES);
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);

            if (uri != null) {
                try (OutputStream outputStream = getContentResolver().openOutputStream(uri)) {
                    if (outputStream != null) {
                        mapBitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream);
                        Toast.makeText(this, "Zapisano", Toast.LENGTH_SHORT).show();
                        Log.v(TAG, "Zapis udany" + uri);
                    }
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Błąd zapisu", Toast.LENGTH_SHORT).show();
            Log.v(TAG, "Zapis nieudany", e);
        }
    }

    protected void shareLocation() {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, format("%s : %s", location.getLongitude(), location.getLatitude()));

        startActivity(intent);
    }

}