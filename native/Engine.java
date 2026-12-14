package top.zhanghc.meiyun;

import android.content.*;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

final class Engine implements AutoCloseable {
    final String key=UUID.randomUUID().toString();
    final int api=port(), socks=port();
    final File dir;
    Process process;
    final List<String> names=new ArrayList<>();
    static int port(){
        try(ServerSocket s=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){return s.getLocalPort();}
        catch(IOException e){throw new IllegalStateException(e);}
    }
    Engine(Context context){
        dir=new File(context.getCacheDir(),"core-"+key);dir.mkdir();
    }
    String read(HttpURLConnection c)throws Exception{
        c.setInstanceFollowRedirects(false);
        c.setReadTimeout(7000);c.setConnectTimeout(5000);
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1){out.write(buf,0,n);if(out.size()>4194304)throw new IOException();}
            return out.toString("UTF-8");
        }finally{c.disconnect();}
    }
    File write(String path,String text)throws IOException{
        File f=new File(dir,path);
        try(FileOutputStream os=new FileOutputStream(f)){os.write(text.getBytes("UTF-8"));}
        return f;
    }
    String call(String path,String body)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL("http://127.0.0.1:"+api+path).openConnection(Proxy.NO_PROXY);
        c.setRequestProperty("Authorization","Bearer "+key);
        if(body!=null){
            c.setRequestMethod("PUT");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
            try(OutputStream os=c.getOutputStream()){os.write(body.getBytes("UTF-8"));}
        }
        return read(c);
    }
    void open(Context context,String token)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL("https://api.zhanghc.top/api/subscribe?token="+Uri.encode(token)).openConnection();
        c.setRequestProperty("User-Agent","clash.meta/1.19.35");
        start(context,read(c));
    }
    void start(Context ctx,String data)throws Exception{
        write("nodes.yaml",data);
        try(InputStream in=ctx.getAssets().open("cn.txt");FileOutputStream out=new FileOutputStream(new File(dir,"cn.txt"))){
            byte[] buf=new byte[8192];int count;
            while((count=in.read(buf))!=-1)out.write(buf,0,count);
        }
        StringBuilder rules=new StringBuilder("rules:\n");
        for(String domain:"cn baidu.com qq.com weixin.com taobao.com tmall.com jd.com alipay.com bilibili.com douyin.com 163.com sina.com zhihu.com mi.com huawei.com aliyun.com tencent.com meituan.com amap.com".split(" "))
            rules.append("  - DOMAIN-SUFFIX,").append(domain).append(",DIRECT\n");
        for(String cidr:"10.0.0.0/8 172.16.0.0/12 192.168.0.0/16 127.0.0.0/8 169.254.0.0/16".split(" "))
            rules.append("  - IP-CIDR,").append(cidr).append(",DIRECT,no-resolve\n");
        rules.append("  - RULE-SET,China,DIRECT\n  - MATCH,MeiRoute\n");
        write("config.yaml","socks-port: "+socks+"\nallow-lan: false\nmode: rule\nlog-level: silent\nexternal-controller: 127.0.0.1:"+api+
            "\nsecret: "+key+"\nauthentication: ['mei:"+key+"']\nproxy-providers:\n  Plan:\n    type: file\n    path: ./nodes.yaml\nproxy-groups:\n  - name: MeiRoute\n    type: select\n    proxies: [自动测速, 故障切换]\n    use: [Plan]\n"+
            "  - {name: 自动测速, type: url-test, use: [Plan], url: 'https://www.gstatic.com/generate_204', interval: 600, tolerance: 80}\n"+
            "  - {name: 故障切换, type: fallback, use: [Plan], url: 'https://www.gstatic.com/generate_204', interval: 300}\n"+
            "rule-providers:\n  China: {type: file, behavior: ipcidr, format: text, path: ./cn.txt}\n"+
            "sniffer:\n  enable: true\n  override-destination: false\n  sniff:\n    TLS: {ports: [443]}\n    HTTP: {ports: [80]}\n"+rules);
        process=new ProcessBuilder(ctx.getApplicationInfo().nativeLibraryDir+"/libmihomo.so","-d",dir.getPath())
            .directory(dir).redirectErrorStream(true).redirectOutput(new File("/dev/null")).start();
        for(int i=0;i<70&&process.isAlive();i++){
            try{
                JSONArray a=new JSONObject(call("/proxies/MeiRoute",null)).getJSONArray("all");
                for(int j=0;j<a.length();j++){String n=a.getString(j);if(!"COMPATIBLE".equals(n))names.add(n);}
                if(!names.isEmpty())return;
            }catch(IOException ignored){}
            Thread.sleep(100);
        }
        throw new IOException("线路不可用");
    }
    int delay(String name)throws Exception{
        String path=("自动测速".equals(name)||"故障切换".equals(name))?"/proxies/"+Uri.encode(name)+"/delay":"/providers/proxies/Plan/"+Uri.encode(name)+"/healthcheck";
        int ms=new JSONObject(call(path+"?timeout=4500&url="+Uri.encode("https://www.gstatic.com/generate_204"),null)).getInt("delay");
        if(ms<=0)throw new IOException();return ms;
    }
    void select(String name)throws Exception{
        if(!names.contains(name))throw new IOException();
        call("/proxies/MeiRoute",new JSONObject().put("name",name).toString());
    }
    public void close(){
        if(process!=null)process.destroy();
        File[] files=dir.listFiles();if(files!=null)for(File f:files)f.delete();
        dir.delete();
    }
}
