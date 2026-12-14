package top.zhanghc.meiyun;
import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import hev.htproxy.TProxyService;
import java.net.URL;
import java.io.*;
import org.json.*;
import javax.net.ssl.HttpsURLConnection;

public class Tunnel extends VpnService {
    static volatile long active;
    static volatile String state="";
    volatile boolean closed;
    static volatile Tunnel owner;
    static void disconnect(){
        Tunnel service=owner;
        if(service!=null)service.shutdown();
    }
    void shutdown(){
        if(closed)return;
        closed=true;
        if(owner==this){owner=null;active=0;state="";live=null;}
        stopForeground(STOP_FOREGROUND_REMOVE);
        queue.execute(()->{
            try{if(tun!=null)TProxyService.TProxyStopService();}catch(LinkageError ignored){}
            try{if(tun!=null)tun.close();}catch(IOException ignored){}
            if(core!=null)core.close();
        });
        stopSelf();
    }
    static volatile Engine live;
    Engine core;
    ParcelFileDescriptor tun;
    static final java.util.concurrent.ExecutorService queue=java.util.concurrent.Executors.newSingleThreadExecutor();
    void foreground(String status){
        state=status;
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("vpn","连接状态",2));
        PendingIntent end=PendingIntent.getService(this,3,new Intent(this,Tunnel.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        startForeground(745,new Notification.Builder(this,"vpn").setSmallIcon(getApplicationInfo().icon)
            .setContentTitle("美云").setContentText(status).setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this,4,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE))
            .addAction(new Notification.Action.Builder(null,"断开",end).build()).build());
    }
    public int onStartCommand(Intent i,int flags,int start){
        if(i==null||"stop".equals(i.getAction())){shutdown();return START_NOT_STICKY;}
        if(active!=0)return START_NOT_STICKY;
        owner=this;closed=false;
        active=i.getLongExtra("id",0);
        foreground("正在连接");
        queue.execute(()->runTunnel(i.getStringExtra("sub")));
        return START_NOT_STICKY;
    }
    void runTunnel(String token){
        String error="无法读取套餐线路";
        try{
            core=new Engine(this);
            core.open(this,token);
            if(closed)return;
            String k="route."+active;
            SharedPreferences prefs=getSharedPreferences("native",0);
            String name=prefs.getString(k,"");
            if(!core.names.contains(name))name=core.names.get(0);
            error="无法选择线路";
            core.select(name);
            if(closed)return;
            prefs.edit().putString(k,name).apply();
            error="系统 VPN 启动失败";
            File config=core.write("bridge.yml","tunnel:\n  mtu: 1500\nsocks5:\n  address: 127.0.0.1\n  port: "+core.socks+"\n  username: mei\n  password: "+core.key+"\n  udp: udp\n");
            tun=new Builder().setSession("美云").setMtu(1500).addAddress("10.77.0.1",30).addRoute("0.0.0.0",0)
                .addDnsServer("1.1.1.1").addDisallowedApplication(getPackageName()).establish();
            if(tun==null||!TProxyService.TProxyStartService(config.getPath(),tun.getFd()))throw new IOException();
            Handler handler=new Handler(Looper.getMainLooper());
            handler.post(new Runnable(){
                public void run(){
                    if(closed)return;
                    if(!core.process.isAlive()||!TProxyService.TProxyIsRunning()){shutdown();return;}
                    if(live==null){live=core;foreground("已连接");}
                    handler.postDelayed(this,2000);
                }
            });
        }catch(Exception|LinkageError e){
            String reason=error;
            new Handler(Looper.getMainLooper()).post(()->{
                if(!closed){android.widget.Toast.makeText(this,reason,1).show();shutdown();}
            });
        }
    }
    public void onRevoke(){new Handler(Looper.getMainLooper()).post(this::shutdown);}
    public void onDestroy(){
        shutdown();
        super.onDestroy();
    }
}
