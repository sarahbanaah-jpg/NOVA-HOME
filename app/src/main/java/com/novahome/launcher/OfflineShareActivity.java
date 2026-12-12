package com.novahome.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import com.google.android.gms.common.api.Status;
import com.google.android.gms.nearby.Nearby;
import com.google.android.gms.nearby.connection.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Local offline file transfer using Nearby Connections. No internet account or cloud upload is used. */
public final class OfflineShareActivity extends Activity {
    private static final String SERVICE_ID="com.novahome.launcher.NEXORA_OFFLINE";
    private static final int PICK_FILE=9201, SAVE_FILE=9202, PERMISSIONS=9203;
    private ConnectionsClient client;
    private LinearLayout root, devices;
    private TextView state, selected;
    private Button send, save;
    private Uri selectedUri;
    private String selectedName="nexora-file";
    private String endpointId="";
    private ParcelFileDescriptor outgoingDescriptor;
    private Payload outgoingPayload;
    private File pendingReceived;
    private String pendingReceivedName="received-file";
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final Map<Long,Payload> incomingFiles=new ConcurrentHashMap<>();
    private final Map<Long,Payload> completedFiles=new ConcurrentHashMap<>();
    private final Map<Long,String> incomingNames=new ConcurrentHashMap<>();

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(0xFF070710);getWindow().setNavigationBarColor(0xFF070710);
        client=Nearby.getConnectionsClient(this);
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(18),dp(26),dp(18),dp(18));root.setBackgroundColor(0xFF070710);setContentView(root);
        TextView back=label("‹  NEXORA DROP · OFFLINE",20,0xFFE8C56A,true);root.addView(back);back.setOnClickListener(v->finish());
        root.addView(label("Transfer directly between nearby Android devices. No mobile data or Wi-Fi internet is needed.",13,0xFFC4C0CC,false),lp(-1,-2,8,12));
        TextView start=button("FIND NEARBY DEVICES");root.addView(start,lp(-1,50,0,8));start.setOnClickListener(v->startNearby());
        TextView stop=button("STOP DISCOVERY");root.addView(stop,lp(-1,44,0,8));stop.setOnClickListener(v->stopNearby());
        root.addView(label("NEARBY DEVICES",12,0xFFE8C56A,true),lp(-1,-2,12,6));
        ScrollView scroll=new ScrollView(this);devices=new LinearLayout(this);devices.setOrientation(1);scroll.addView(devices);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        selected=label("No file selected",13,0xFFECEAF2,false);root.addView(selected,lp(-1,-2,10,6));
        TextView choose=button("CHOOSE FILE");root.addView(choose,lp(-1,48,0,8));choose.setOnClickListener(v->chooseFile());
        send=button("SEND FILE");send.setEnabled(false);root.addView(send,lp(-1,48,0,8));send.setOnClickListener(v->sendFile());
        save=button("SAVE RECEIVED FILE");save.setVisibility(View.GONE);root.addView(save,lp(-1,48,0,8));save.setOnClickListener(v->saveReceived());
        state=label("Ready. Both devices should open NEXORA DROP and start discovery.",12,0xFFAAA5B5,false);root.addView(state,lp(-1,-2,12,0));
    }

    private void startNearby(){
        if(!hasPermissions()){requestPermissions(requiredPermissions(),PERMISSIONS);return;}
        WifiManager wifi=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
        BluetoothAdapter bluetooth=BluetoothAdapter.getDefaultAdapter();
        if(wifi!=null&&!wifi.isWifiEnabled() || bluetooth!=null&&!bluetooth.isEnabled()){
            new AlertDialog.Builder(this).setTitle("Enable nearby radios")
                .setMessage("Android now requires Wi-Fi and Bluetooth to be enabled manually before nearby transfers. Turn both on, then return here.")
                .setNegativeButton("CANCEL",null)
                .setPositiveButton("WI-FI SETTINGS",(d,w)->startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)))
                .setNeutralButton("BLUETOOTH SETTINGS",(d,w)->startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS))).show();
            return;
        }
        String deviceName=Build.MODEL==null?"NEXORA device":Build.MODEL;
        AdvertisingOptions advertising=new AdvertisingOptions.Builder().setStrategy(Strategy.P2P_POINT_TO_POINT).build();
        DiscoveryOptions discovery=new DiscoveryOptions.Builder().setStrategy(Strategy.P2P_POINT_TO_POINT).build();
        client.startAdvertising(deviceName,SERVICE_ID,connectionLifecycle,advertising)
            .addOnSuccessListener(v->setState("Advertising. Waiting for nearby NEXORA devices…"))
            .addOnFailureListener(e->setState("Advertising failed: "+e.getMessage()));
        client.startDiscovery(SERVICE_ID,endpointDiscovery,discovery)
            .addOnSuccessListener(v->setState("Searching nearby. Keep this screen open on both devices…"))
            .addOnFailureListener(e->setState("Discovery failed: "+e.getMessage()));
    }

    private final EndpointDiscoveryCallback endpointDiscovery=new EndpointDiscoveryCallback(){
        @Override public void onEndpointFound(String id,DiscoveredEndpointInfo info){
            runOnUiThread(()->{
                TextView device=button("CONNECT · "+info.getEndpointName());
                devices.addView(device,lp(-1,46,5,0));
                device.setOnClickListener(v->{
                    setState("Requesting secure connection to "+info.getEndpointName()+"…");
                    client.requestConnection(Build.MODEL==null?"NEXORA":Build.MODEL,id,connectionLifecycle)
                        .addOnFailureListener(e->setState("Connection request failed: "+e.getMessage()));
                });
            });
        }
        @Override public void onEndpointLost(String id){runOnUiThread(()->setState("A nearby device moved out of range."));}
    };

    private final ConnectionLifecycleCallback connectionLifecycle=new ConnectionLifecycleCallback(){
        @Override public void onConnectionInitiated(String id,ConnectionInfo info){
            runOnUiThread(()->new AlertDialog.Builder(OfflineShareActivity.this)
                .setTitle("Verify nearby device")
                .setMessage("Connect to "+info.getEndpointName()+"?\n\nCompare this code on both devices:\n"+info.getAuthenticationDigits())
                .setNegativeButton("REJECT",(d,w)->client.rejectConnection(id))
                .setPositiveButton("ACCEPT",(d,w)->client.acceptConnection(id,payloadCallback)
                    .addOnFailureListener(e->setState("Could not accept connection: "+e.getMessage()))).show());
        }
        @Override public void onConnectionResult(String id,ConnectionResolution resolution){
            runOnUiThread(()->{
                Status result=resolution.getStatus();
                if(result.getStatusCode()==ConnectionsStatusCodes.STATUS_OK){
                    endpointId=id;send.setEnabled(selectedUri!=null);
                    setState("Connected securely. Choose a file and send it directly.");
                }else{endpointId="";send.setEnabled(false);setState("Connection was not established. Try again.");}
            });
        }
        @Override public void onDisconnected(String id){
            runOnUiThread(()->{if(id.equals(endpointId)){endpointId="";send.setEnabled(false);}setState("Nearby device disconnected.");});
        }
    };

    private final PayloadCallback payloadCallback=new PayloadCallback(){
        @Override public void onPayloadReceived(String id,Payload payload){
            if(payload.getType()==Payload.Type.BYTES){
                try{
                    String metadata=new String(payload.asBytes(),StandardCharsets.UTF_8);
                    int split=metadata.indexOf(':');
                    if(split>0){long fileId=Long.parseLong(metadata.substring(0,split));incomingNames.put(fileId,metadata.substring(split+1));tryProcess(fileId);}
                }catch(Exception ignored){}
            }else if(payload.getType()==Payload.Type.FILE){
                incomingFiles.put(payload.getId(),payload);
            }
        }
        @Override public void onPayloadTransferUpdate(String id,PayloadTransferUpdate update){
            if(update.getStatus()==PayloadTransferUpdate.Status.SUCCESS){
                Payload file=incomingFiles.remove(update.getPayloadId());
                if(file!=null){completedFiles.put(update.getPayloadId(),file);tryProcess(update.getPayloadId());}
                if(outgoingPayload!=null&&outgoingPayload.getId()==update.getPayloadId()){
                    try{outgoingPayload.close();}catch(Exception ignored){}
                    outgoingPayload=null;
                    if(outgoingDescriptor!=null){try{outgoingDescriptor.close();}catch(Exception ignored){}outgoingDescriptor=null;}
                    runOnUiThread(()->setState("File transfer completed."));
                }
            }else if(update.getStatus()==PayloadTransferUpdate.Status.FAILURE){
                runOnUiThread(()->setState("Transfer failed. Keep both devices nearby and retry."));
            }else{
                long total=update.getTotalBytes(),done=update.getBytesTransferred();
                if(total>0)runOnUiThread(()->setState("Transferring… "+(int)(done*100/total)+"%"));
            }
        }
    };

    private void tryProcess(long id){
        Payload payload=completedFiles.get(id);String name=incomingNames.get(id);
        if(payload==null||name==null)return;
        completedFiles.remove(id);incomingNames.remove(id);
        Uri source=payload.asFile().asUri();
        io.execute(()->{
            File target=new File(getCacheDir(),safeName(name));
            try(InputStream in=getContentResolver().openInputStream(source);OutputStream out=new FileOutputStream(target)){
                if(in==null)throw new IOException("Incoming file could not be opened.");
                byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
                payload.close();
                try{getContentResolver().delete(source,null,null);}catch(Exception ignored){}
                runOnUiThread(()->{
                    pendingReceived=target;pendingReceivedName=safeName(name);save.setVisibility(View.VISIBLE);
                    setState("Received "+pendingReceivedName+". Tap SAVE RECEIVED FILE to choose where to store it.");
                });
            }catch(Exception e){runOnUiThread(()->setState("Could not prepare received file: "+e.getMessage()));}
        });
    }

    private void chooseFile(){
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT);pick.setType("*/*");pick.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(pick,PICK_FILE);
    }

    private void sendFile(){
        if(endpointId.isEmpty()){setState("Connect to a nearby device first.");return;}
        if(selectedUri==null){setState("Choose a file first.");return;}
        io.execute(()->{
            try{
                outgoingDescriptor=getContentResolver().openFileDescriptor(selectedUri,"r");
                if(outgoingDescriptor==null)throw new IOException("Selected file could not be opened.");
                outgoingPayload=Payload.fromFile(outgoingDescriptor);
                outgoingPayload.setFileName(selectedName);
                byte[] metadata=(outgoingPayload.getId()+":"+safeName(selectedName)).getBytes(StandardCharsets.UTF_8);
                client.sendPayload(endpointId,Payload.fromBytes(metadata));
                client.sendPayload(endpointId,outgoingPayload)
                    .addOnFailureListener(e->runOnUiThread(()->setState("Send failed: "+e.getMessage())));
                runOnUiThread(()->setState("Sending "+selectedName+" directly to nearby device…"));
            }catch(Exception e){runOnUiThread(()->setState("Could not send file: "+e.getMessage()));}
        });
    }

    private void saveReceived(){
        if(pendingReceived==null||!pendingReceived.exists()){setState("No received file is ready.");return;}
        Intent saveIntent=new Intent(Intent.ACTION_CREATE_DOCUMENT);saveIntent.setType("*/*");
        saveIntent.addCategory(Intent.CATEGORY_OPENABLE);saveIntent.putExtra(Intent.EXTRA_TITLE,pendingReceivedName);
        startActivityForResult(saveIntent,SAVE_FILE);
    }

    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        if(request==PICK_FILE){
            selectedUri=uri;selectedName="nexora-file";
            try(Cursor c=getContentResolver().query(uri,null,null,null,null)){
                if(c!=null&&c.moveToFirst()){int ix=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(ix>=0)selectedName=c.getString(ix);}
            }catch(Exception ignored){}
            selected.setText("Selected: "+selectedName);send.setEnabled(!endpointId.isEmpty());
        }else if(request==SAVE_FILE){
            Uri destination=uri;File source=pendingReceived;
            io.execute(()->{
                try(InputStream in=new FileInputStream(source);OutputStream out=getContentResolver().openOutputStream(destination,"w")){
                    if(out==null)throw new IOException("Save location could not be opened.");
                    byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
                    source.delete();pendingReceived=null;
                    runOnUiThread(()->{save.setVisibility(View.GONE);setState("Saved "+pendingReceivedName+" successfully.");});
                }catch(Exception e){runOnUiThread(()->setState("Save failed: "+e.getMessage()));}
            });
        }
    }

    private boolean hasPermissions(){for(String p:requiredPermissions())if(checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED)return false;return true;}
    private String[] requiredPermissions(){
        java.util.ArrayList<String> p=new java.util.ArrayList<>();
        if(Build.VERSION.SDK_INT>=31){p.add(Manifest.permission.BLUETOOTH_ADVERTISE);p.add(Manifest.permission.BLUETOOTH_CONNECT);p.add(Manifest.permission.BLUETOOTH_SCAN);}
        if(Build.VERSION.SDK_INT>=32)p.add(Manifest.permission.NEARBY_WIFI_DEVICES);
        else if(Build.VERSION.SDK_INT>=29)p.add(Manifest.permission.ACCESS_FINE_LOCATION);
        else if(Build.VERSION.SDK_INT>=23)p.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        return p.toArray(new String[0]);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(request,permissions,grants);
        if(request==PERMISSIONS){
            boolean ok=grants.length>0;for(int g:grants)if(g!=PackageManager.PERMISSION_GRANTED)ok=false;
            if(ok)startNearby();else setState("Nearby permissions are required for offline discovery and transfer.");
        }
    }

    private void stopNearby(){
        try{client.stopAdvertising();client.stopDiscovery();client.stopAllEndpoints();}catch(Exception ignored){}
        endpointId="";send.setEnabled(false);setState("Nearby discovery stopped.");
    }
    private String safeName(String name){return name==null?"nexora-file":name.replaceAll("[^A-Za-z0-9._-]","_").trim().replaceAll("_+","_");}
    private void setState(String message){if(state!=null)state.setText(message);}
    private TextView label(String value,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,android.graphics.Typeface.BOLD);return t;}
    private Button button(String value){Button b=new Button(this);b.setText(value);b.setTextColor(0xFF17120A);b.setTextSize(13);b.setAllCaps(false);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFE8C56A));return b;}
    private LinearLayout.LayoutParams lp(int w,int h,int top,int bottom){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));p.topMargin=dp(top);p.bottomMargin=dp(bottom);return p;}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    @Override public void onBackPressed(){stopNearby();super.onBackPressed();}
    @Override protected void onDestroy(){stopNearby();io.shutdownNow();super.onDestroy();}
}
