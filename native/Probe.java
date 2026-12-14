package top.zhanghc.meiyun;
import java.io.*;
import java.net.*;
import org.json.*;
import javax.net.ssl.*;
public class Probe extends android.app.Activity {
 void log(String s){android.util.Log.i("RouteProbe",s);}
 void test(Engine e,String host)throws Exception{
    try(Socket s=new Socket("127.0.0.1",e.socks)){
        s.setSoTimeout(10000);
        DataOutputStream out=new DataOutputStream(s.getOutputStream());
        DataInputStream in=new DataInputStream(s.getInputStream());
        out.write(new byte[]{5,1,2});
        if(in.readUnsignedShort()!=1282)throw new IOException("auth");
        out.writeByte(1);out.writeByte(3);out.writeBytes("mei");out.writeByte(e.key.length());out.writeBytes(e.key);
        if(in.readUnsignedShort()!=256)throw new IOException("auth2");
        out.write(new byte[]{5,1,0,3});out.writeByte(host.length());out.writeBytes(host);out.writeShort(443);
        if(in.readUnsignedShort()!=1280)throw new IOException("socks");
        in.readByte();int type=in.readUnsignedByte();in.readFully(new byte[(type==1?4:type==4?16:in.readUnsignedByte())+2]);
        SSLSocket tls=(SSLSocket)((SSLSocketFactory)SSLSocketFactory.getDefault()).createSocket(s,host,443,true);
        tls.startHandshake();
        JSONArray a=new JSONObject(e.call("/connections",null)).getJSONArray("connections");
        for(int i=0;i<a.length();i++){
            JSONObject c=a.getJSONObject(i);
            if(host.equals(c.getJSONObject("metadata").optString("host")))log(host+" "+c.optString("rule")+" direct="+c.getJSONArray("chains").toString().contains("DIRECT"));
        }
        tls.getOutputStream().write(("GET / HTTP/1.1\r\nHost: "+host+"\r\nConnection: close\r\n\r\n").getBytes());
        log(host+" "+new BufferedReader(new InputStreamReader(tls.getInputStream())).readLine());tls.close();
    }
 }
 public void onCreate(android.os.Bundle b){
  super.onCreate(b);
  new Thread(()->{
   try(Engine e=new Engine(this)){
    String token=new BufferedReader(new InputStreamReader(openFileInput("input"))).readLine().trim();
    deleteFile("input");
    e.open(this,token);
    log("choices "+e.names.size());
    for(String n:new String[]{"自动测速","故障切换",e.names.get(e.names.size()-1)}){
        e.select(n);log("selected "+new JSONObject(e.call("/proxies/MeiRoute",null)).getString("now").equals(n));
        for(String h:new String[]{"www.baidu.com","example.org"})try{test(e,h);}catch(Exception ex){log(h+" "+ex.getClass().getSimpleName());}
    }
   }catch(Throwable t){log(t.getClass().getSimpleName()+" "+t.getStackTrace()[0]);}
   log("done");
  }).start();
 }
}
