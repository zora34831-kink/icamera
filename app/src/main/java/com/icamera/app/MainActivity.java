package com.icamera.app;

import android.Manifest;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.CameraMetadata;
import android.util.Range;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.view.MotionEvent;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.content.Intent;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.*;
import androidx.camera.camera2.interop.Camera2CameraControl;
import androidx.camera.camera2.interop.Camera2CameraInfo;
import androidx.camera.camera2.interop.CaptureRequestOptions;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.*;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.Executor;

public class MainActivity extends AppCompatActivity {
    private PreviewView previewView;
    private ImageCapture imageCapture;
    private VideoCapture<Recorder> videoCapture;
    private Recording recording;
    private Camera camera;
    private ProcessCameraProvider provider;
    private CameraSelector selector = CameraSelector.DEFAULT_BACK_CAMERA;
    private boolean front=false, videoMode=false, torch=false, pro=false;
    private TextView capture, status, flash, proStatus;
    private View proPanel;
    private Uri lastUri;
    private int whiteBalanceIndex = 0;
    private Range<Integer> isoRange;
    private Range<Long> exposureTimeRange;
    private float minFocusDistance;
    private boolean manualSensorSupported;
    private boolean updatingControls = false;
    private final int[] whiteBalanceModes = {CaptureRequest.CONTROL_AWB_MODE_AUTO, CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT, CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT, CaptureRequest.CONTROL_AWB_MODE_SHADE, CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT, CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT};
    private final String[] whiteBalanceNames = {"OTOMATIS", "SIANG", "BERAWAN", "TEDUH", "LAMPU", "NEON"};
    private CubeLut selectedLut;
    private final ActivityResultLauncher<String> lutPicker=registerForActivityResult(new ActivityResultContracts.GetContent(),uri->{if(uri!=null)loadLut(uri);});
    private final Executor executor = ContextCompat.getMainExecutor(this);

    private final ActivityResultLauncher<String[]> permissions = registerForActivityResult(
        new ActivityResultContracts.RequestMultiplePermissions(), result -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) startCamera();
            else toast("Izin kamera diperlukan.");
        });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setFlags(1024,1024);
        setContentView(R.layout.activity_main);
        previewView=findViewById(R.id.viewFinder);
        capture=findViewById(R.id.captureButton);
        status=findViewById(R.id.statusText);
        flash=findViewById(R.id.flashButton);
        proPanel=findViewById(R.id.proPanel);
        proStatus=findViewById(R.id.proStatus);
        bindUi();
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) startCamera();
        else permissions.launch(new String[]{Manifest.permission.CAMERA,Manifest.permission.RECORD_AUDIO});
    }

    private void bindUi() {
        previewView.setOnTouchListener((view, event) -> {
            if (event.getAction() == MotionEvent.ACTION_UP && camera != null && pro) {
                MeteringPointFactory factory = previewView.getMeteringPointFactory();
                MeteringPoint point = factory.createPoint(event.getX(), event.getY());
                FocusMeteringAction action = new FocusMeteringAction.Builder(point)
                    .setAutoCancelDuration(3, java.util.concurrent.TimeUnit.SECONDS)
                    .build();
                camera.getCameraControl().startFocusAndMetering(action);
                proStatus.setText("Fokus dan pengukuran cahaya diarahkan ke titik sentuh");
                return true;
            }
            return pro && event.getAction() == MotionEvent.ACTION_DOWN;
        });
        findViewById(R.id.captureButton).setOnClickListener(v -> captureMedia());
        findViewById(R.id.switchButton).setOnClickListener(v -> { front=!front; selector=front?CameraSelector.DEFAULT_FRONT_CAMERA:CameraSelector.DEFAULT_BACK_CAMERA; startCamera(); });
        findViewById(R.id.flashButton).setOnClickListener(v -> {
            if(camera==null || front){toast("Flash tidak tersedia.");return;}
            torch=!torch; camera.getCameraControl().enableTorch(torch); flash.setText(torch?"FLASH ON":"FLASH");
        });
        findViewById(R.id.galleryButton).setOnClickListener(v -> openGallery());
        findViewById(R.id.photoMode).setOnClickListener(v -> setMode(false,false));
        findViewById(R.id.videoMode).setOnClickListener(v -> setMode(true,false));
        findViewById(R.id.proMode).setOnClickListener(v -> setMode(false,true));
        findViewById(R.id.lutMode).setOnClickListener(v -> { if(selectedLut==null) lutPicker.launch("*/*"); else applyLutToLastPhoto(); });
        findViewById(R.id.whiteBalanceButton).setOnClickListener(v -> cycleWhiteBalance());
        findViewById(R.id.infoButton).setOnClickListener(v -> toast("iCAMERA 2.0.0 • Dikembangkan oleh Zora Dev"));
        findViewById(R.id.zoom1).setOnClickListener(v -> zoom(1f));
        findViewById(R.id.zoom2).setOnClickListener(v -> zoom(2f));
        findViewById(R.id.zoom3).setOnClickListener(v -> zoom(3f));
        setupProControls();
        ((SeekBar)findViewById(R.id.exposureSeek)).setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int p,boolean user){ if(user && camera!=null){ int range=camera.getCameraInfo().getExposureState().getExposureCompensationRange().getUpper(); int lower=camera.getCameraInfo().getExposureState().getExposureCompensationRange().getLower(); int value=lower+(int)((range-lower)*p/100f); camera.getCameraControl().setExposureCompensationIndex(value); proStatus.setText("Kompensasi eksposur: "+value); } }
            public void onStartTrackingTouch(SeekBar b){} public void onStopTrackingTouch(SeekBar b){}
        });
    }

    private void setupProControls() {
        SeekBar iso = findViewById(R.id.isoSeek);
        SeekBar shutter = findViewById(R.id.shutterSeek);
        SeekBar focus = findViewById(R.id.focusSeek);
        iso.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b,int p,boolean user) {
                if (!user || !manualSensorSupported || camera == null || isoRange == null) return;
                int value = isoRange.getLower() + Math.round((isoRange.getUpper()-isoRange.getLower()) * p / 1000f);
                applyManualSensor(value, currentExposureTime());
                ((TextView)findViewById(R.id.isoValue)).setText("ISO " + value);
            }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        });
        shutter.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b,int p,boolean user) {
                if (!user || !manualSensorSupported || camera == null || exposureTimeRange == null) return;
                long min=exposureTimeRange.getLower(), max=exposureTimeRange.getUpper();
                long value=(long)(min*Math.pow((double)max/min,p/1000.0));
                applyManualSensor(currentIso(), value);
                ((TextView)findViewById(R.id.shutterValue)).setText("RANA 1/" + Math.max(1,Math.round(1_000_000_000.0/value)) + " dtk");
            }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        });
        focus.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b,int p,boolean user) {
                if (!user || camera == null || minFocusDistance <= 0) return;
                float distance = minFocusDistance * (1000-p)/1000f;
                try {
                    CaptureRequestOptions opts = new CaptureRequestOptions.Builder()
                        .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                        .setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, distance).build();
                    Camera2CameraControl.from(camera.getCameraControl()).setCaptureRequestOptions(opts);
                    ((TextView)findViewById(R.id.focusValue)).setText("FOKUS " + String.format(Locale.US,"%.2f",distance) + "D");
                } catch (Exception e) { proStatus.setText("Fokus manual tidak tersedia."); }
            }
            public void onStartTrackingTouch(SeekBar b) {}
            public void onStopTrackingTouch(SeekBar b) {}
        });
    }

    private int currentIso() {
        SeekBar b=findViewById(R.id.isoSeek);
        if (isoRange==null) return 100;
        return isoRange.getLower()+Math.round((isoRange.getUpper()-isoRange.getLower())*b.getProgress()/1000f);
    }

    private long currentExposureTime() {
        if (exposureTimeRange==null) return 10_000_000L;
        int p=((SeekBar)findViewById(R.id.shutterSeek)).getProgress();
        return (long)(exposureTimeRange.getLower()*Math.pow((double)exposureTimeRange.getUpper()/exposureTimeRange.getLower(),p/1000.0));
    }

    private void applyManualSensor(int iso,long exposureNanos) {
        try {
            CaptureRequestOptions opts=new CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE,CaptureRequest.CONTROL_AE_MODE_OFF)
                .setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY,iso)
                .setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME,exposureNanos)
                .build();
            Camera2CameraControl.from(camera.getCameraControl()).setCaptureRequestOptions(opts);
            proStatus.setText("Eksposur manual aktif");
        } catch(Exception e) { proStatus.setText("Kontrol manual tidak didukung kamera."); }
    }

    private void readCameraCapabilities() {
        manualSensorSupported=false; isoRange=null; exposureTimeRange=null; minFocusDistance=0f;
        try {
            Camera2CameraInfo info=Camera2CameraInfo.from(camera.getCameraInfo());
            int[] caps=info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES);
            if(caps!=null) for(int cap:caps) if(cap==CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) manualSensorSupported=true;
            isoRange=info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE);
            exposureTimeRange=info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE);
            Float min=info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE);
            minFocusDistance=min==null?0f:min;
        } catch(Exception ignored) {}
        boolean sensorOk=manualSensorSupported && isoRange!=null && exposureTimeRange!=null && !front;
        findViewById(R.id.isoSeek).setEnabled(sensorOk);
        findViewById(R.id.shutterSeek).setEnabled(sensorOk);
        findViewById(R.id.focusSeek).setEnabled(minFocusDistance>0f && !front);
        proStatus.setText(sensorOk ? "ISO dan rana manual tersedia" : "ISO/rana manual tidak didukung kamera ini");
        if(!sensorOk) {
            ((TextView)findViewById(R.id.isoValue)).setText("ISO otomatis");
            ((TextView)findViewById(R.id.shutterValue)).setText("RANA otomatis");
        }
    }

    private void cycleWhiteBalance() {
        if (camera == null) return;
        try {
            int[] supported = Camera2CameraInfo.from(camera.getCameraInfo())
                .getCameraCharacteristic(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES);
            if (supported == null || supported.length == 0) {
                toast("Pengaturan white balance tidak didukung kamera ini.");
                return;
            }
            int next = whiteBalanceIndex;
            boolean found = false;
            for (int i = 0; i < whiteBalanceModes.length; i++) {
                next = (whiteBalanceIndex + 1 + i) % whiteBalanceModes.length;
                for (int mode : supported) {
                    if (mode == whiteBalanceModes[next]) { found = true; break; }
                }
                if (found) break;
            }
            if (!found) { toast("Tidak ada mode white balance tambahan."); return; }
            whiteBalanceIndex = next;
            CaptureRequestOptions options = new CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, whiteBalanceModes[next])
                .build();
            Camera2CameraControl.from(camera.getCameraControl()).setCaptureRequestOptions(options);
            ((TextView)findViewById(R.id.whiteBalanceButton)).setText(whiteBalanceNames[next]);
            proStatus.setText("White balance: " + whiteBalanceNames[next]);
        } catch (Exception e) {
            toast("White balance tidak dapat diubah pada kamera ini.");
        }
    }

    private void setMode(boolean video, boolean proMode) {
        videoMode=video; pro=proMode; proPanel.setVisibility(pro?View.VISIBLE:View.GONE);
        capture.setText(videoMode?(recording==null?"●":"■"):"●");
        status.setText(videoMode?"MODE VIDEO":(pro?"MODE PRO":"MODE FOTO"));
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future=ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                provider=future.get();
                Preview preview=new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                imageCapture=new ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setJpegQuality(95).build();
                Recorder recorder=new Recorder.Builder().setQualitySelector(QualitySelector.from(Quality.HD)).build();
                videoCapture=VideoCapture.withOutput(recorder);
                provider.unbindAll();
                camera=provider.bindToLifecycle(this,selector,preview,imageCapture,videoCapture);
                readCameraCapabilities();
                status.setText(front?"KAMERA DEPAN":"KAMERA BELAKANG");
            } catch(Exception e){ toast("Kamera gagal dibuka: "+e.getMessage()); }
        },executor);
    }

    private void captureMedia() {
        if(videoMode){ if(recording==null) startVideo(); else { recording.stop(); recording=null; capture.setText("●"); } }
        else takePhoto();
    }

    private void takePhoto() {
        if(imageCapture==null)return;
        String stamp=new SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US).format(new Date());
        ContentValues values=new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME,"iCAMERA_"+stamp+".jpg");
        values.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");
        if(Build.VERSION.SDK_INT>=29) values.put(MediaStore.Images.Media.RELATIVE_PATH,"DCIM/iCAMERA");
        ImageCapture.OutputFileOptions output=new ImageCapture.OutputFileOptions.Builder(getContentResolver(),MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values).build();
        imageCapture.takePicture(output,executor,new ImageCapture.OnImageSavedCallback(){
            @Override public void onImageSaved(@NonNull ImageCapture.OutputFileResults result){
                lastUri=result.getSavedUri();
                if(lastUri!=null) { if(selectedLut!=null) applyLut(lastUri); applyWatermark(lastUri); }
                toast("Foto disimpan di DCIM/iCAMERA");
            }
            @Override public void onError(@NonNull ImageCaptureException e){toast("Gagal mengambil foto: "+e.getMessage());}
        });
    }

    private void applyWatermark(Uri uri) {
        try {
            Bitmap source;
            try(InputStream in=getContentResolver().openInputStream(uri)){ source=BitmapFactory.decodeStream(in); }
            if(source==null)return;
            Bitmap mutable=source.copy(Bitmap.Config.ARGB_8888,true);
            Canvas canvas=new Canvas(mutable);
            float scale=mutable.getWidth()/1080f;
            float pad=28*scale, h=94*scale, y=mutable.getHeight()-pad-h;
            Paint p=new Paint(3);
            p.setColor(0xB8202026);
            RectF box=new RectF(pad,y,mutable.getWidth()-pad,y+h);
            canvas.drawRoundRect(box,h/2,h/2,p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1,1.5f*scale)); p.setColor(0x99FFFFFF);
            canvas.drawRoundRect(box,h/2,h/2,p);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFFFFF); p.setFakeBoldText(true); p.setTextSize(26*scale);
            String device=(Build.MANUFACTURER+" "+Build.MODEL).toUpperCase(Locale.ROOT);
            canvas.drawText(device,pad+24*scale,y+37*scale,p);
            p.setTextSize(19*scale); p.setColor(0xFFE8C34A);
            canvas.drawText("iCAMERA",pad+24*scale,y+68*scale,p);
            p.setColor(0xFFFFFFFF); p.setTextAlign(Paint.Align.RIGHT); p.setTextSize(20*scale); p.setFakeBoldText(true);
            canvas.drawText("FOTO  •  ZORA DEV",mutable.getWidth()-pad-22*scale,y+40*scale,p);
            p.setTextSize(17*scale); p.setFakeBoldText(false);
            String date=new SimpleDateFormat("dd MMM yyyy  •  HH:mm",Locale.getDefault()).format(new Date());
            canvas.drawText(date,mutable.getWidth()-pad-22*scale,y+68*scale,p);
            try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){ mutable.compress(Bitmap.CompressFormat.JPEG,95,out); }
            source.recycle(); mutable.recycle();
        } catch(Exception e){ android.util.Log.e("iCAMERA","Watermark gagal",e); }
    }


    private void loadLut(Uri uri) {
        try(InputStream in=getContentResolver().openInputStream(uri)) {
            selectedLut=CubeLut.read(in);
            ((TextView)findViewById(R.id.lutMode)).setText("LUT AKTIF");
            toast("LUT dimuat. Foto berikutnya akan memakai LUT ini.");
        } catch(Exception e) { selectedLut=null; toast("File LUT tidak valid: "+e.getMessage()); }
    }
    private void applyLutToLastPhoto() {
        if(lastUri==null){toast("Ambil foto terlebih dahulu.");return;}
        applyLut(lastUri); applyWatermark(lastUri); toast("LUT diterapkan ke foto terakhir.");
    }
    private void applyLut(Uri uri) {
        if(selectedLut==null)return;
        try {
            Bitmap src; try(InputStream in=getContentResolver().openInputStream(uri)){src=BitmapFactory.decodeStream(in);}
            if(src==null)return; Bitmap result=selectedLut.apply(src);
            try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out!=null)result.compress(Bitmap.CompressFormat.JPEG,96,out);}
            src.recycle();result.recycle();
        } catch(Exception e){android.util.Log.e("iCAMERA","LUT error",e);}
    }

    private void startVideo() {
        if(videoCapture==null)return;
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            permissions.launch(new String[]{Manifest.permission.CAMERA,Manifest.permission.RECORD_AUDIO}); return;
        }
        ContentValues values=new ContentValues();
        values.put(MediaStore.Video.Media.DISPLAY_NAME,"iCAMERA_"+System.currentTimeMillis()+".mp4");
        values.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");
        if(Build.VERSION.SDK_INT>=29) values.put(MediaStore.Video.Media.RELATIVE_PATH,"DCIM/iCAMERA");
        MediaStoreOutputOptions output=new MediaStoreOutputOptions.Builder(getContentResolver(),MediaStore.Video.Media.EXTERNAL_CONTENT_URI).setContentValues(values).build();
        recording=videoCapture.getOutput().prepareRecording(this,output).withAudioEnabled().start(executor,event->{
            if(event instanceof VideoRecordEvent.Start){ capture.setText("■"); status.setText("SEDANG MEREKAM"); }
            if(event instanceof VideoRecordEvent.Finalize){
                VideoRecordEvent.Finalize end=(VideoRecordEvent.Finalize)event;
                recording=null; capture.setText("●"); status.setText("iCAMERA • ZORA DEV");
                if(!end.hasError()) toast("Video tersimpan di DCIM/iCAMERA"); else toast("Rekaman gagal.");
            }
        });
    }

    private void zoom(float factor) {
        if(camera==null)return;
        float max=camera.getCameraInfo().getZoomState().getValue().getMaxZoomRatio();
        camera.getCameraControl().setZoomRatio(Math.min(factor,max));
    }
    private void openGallery(){
        Intent intent=new Intent(Intent.ACTION_VIEW,MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        try{startActivity(intent);}catch(Exception e){toast("Galeri tidak ditemukan.");}
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override protected void onDestroy(){ if(recording!=null){recording.stop();recording=null;} super.onDestroy(); }
}
