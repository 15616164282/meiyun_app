package top.zhanghc.meiyun;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import org.json.*;
import java.net.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

public class MainActivity extends Activity {
    final int ink=0xff142e37, teal=0xff2054ca, muted=0xff536c73, bg=0xfff1f5f8, mint=0xffe1ebff;
    LinearLayout body, root;
    SharedPreferences prefs;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    int screen, epoch;
    String pending="";
    boolean paying;
    JSONArray news=new JSONArray(), subs=new JSONArray(), methods=new JSONArray();
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout column(){LinearLayout c=new LinearLayout(this);c.setOrientation(1);return c;}
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    void box(View v,int color){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(12));v.setBackground(d);
    }
    TextView label(String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(size>=18)t.setTypeface(Typeface.DEFAULT_BOLD);
        pad(t,0,8);body.addView(t);return t;
    }
    void action(String s,boolean main,Runnable r){
        TextView t=label(s,16,main?Color.WHITE:teal);
        box(t,main?teal:0xffe7eefc);pad(t,14,14);t.setGravity(Gravity.CENTER);
        ((LinearLayout.LayoutParams)t.getLayoutParams()).topMargin=dp(9);
        t.setOnClickListener(v->{v.setScaleX(.96f);v.animate().scaleX(1).setDuration(210);r.run();});
    }
    EditText field(String hint,int type){
        EditText e=new EditText(this);e.setHint(hint);e.setInputType(type);e.setTextSize(16);
        e.setTextColor(ink);e.setHintTextColor(muted);box(e,Color.WHITE);pad(e,16,15);
        body.addView(e);((LinearLayout.LayoutParams)e.getLayoutParams()).topMargin=dp(12);return e;
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    public void onCreate(Bundle b){
        super.onCreate(b);prefs=getSharedPreferences("native",0);
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(8208);
        pending=prefs.getString("order","");
        show(prefs.contains("token")?(getIntent().getBooleanExtra("news",false)?2:0):-1);
    }
    public void onBackPressed(){if(screen==0||screen==-1)super.onBackPressed();else show(screen==-2?-1:screen>=5?4:0);}
    protected void onDestroy(){epoch++;worker.shutdownNow();super.onDestroy();}
    void show(int page){
        epoch++;titles.clear();screen=page;root=column();root.setBackgroundColor(bg);
        ScrollView scroll=new ScrollView(this);body=column();pad(body,22,22);scroll.addView(body);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        body.setTranslationY(dp(13));body.setAlpha(0);body.animate().translationY(0).alpha(1).setDuration(310);
        if(page<0){auth(page==-2);return;}
        String[] names={"首页","商城","消息","联系客服","我的","我的订单","邀请好友","财务中心","通知设置","修改密码"};
        LinearLayout nav=new LinearLayout(this);nav.setBackgroundColor(Color.WHITE);
        for(int i=0;i<5;i++){
            int index=i;TextView t=new TextView(this);t.setText(names[i]);t.setGravity(17);
            t.setTextColor(page==i||page>=5&&i==4?teal:muted);t.setTextSize(14);
            t.setSingleLine();t.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,2);
            if(page==i||page>=5&&i==4){
                t.setTextColor(teal);t.setTypeface(Typeface.DEFAULT_BOLD);
                GradientDrawable line=new GradientDrawable();line.setColor(teal);line.setCornerRadius(dp(2));line.setSize(dp(18),dp(3));
                t.setCompoundDrawablesWithIntrinsicBounds(null,null,null,line);t.setCompoundDrawablePadding(dp(4));
                t.setPadding(0,dp(7),0,0);
            }
            if(i==3){
                FrameLayout slot=new FrameLayout(this);
                t.setOnClickListener(v->show(3));slot.addView(t,-1,-1);
                badge=new TextView(this);badge.setTextColor(Color.WHITE);badge.setTextSize(10);badge.setGravity(17);
                box(badge,0xffce3046);
                FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(dp(18),dp(16),Gravity.TOP|Gravity.END);
                pos.topMargin=dp(1);slot.addView(badge,pos);
                nav.addView(slot,new LinearLayout.LayoutParams(0,dp(56),1));continue;
            }
            t.setOnClickListener(v->show(index));nav.addView(t,new LinearLayout.LayoutParams(0,dp(56),1));
        }
        root.addView(nav);drawBadge();
        LinearLayout content=body;
        body=new LinearLayout(this);body.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(body,-1,-2);
        brand(38);
        TextView heading=label(page==0?"美云  MeiYun":page==5?"我的订单":names[page],24,ink);
        pad(heading,10,10);body=content;
        scheduleInbox(1200);
        if(page==0||page==2)refresh();
        if(page==1)label("选择适合你的流量和使用周期",15,muted);if(page==1||page==5)list(page==1);
        if(page==3)support();
        if(page>=5){
            heading.setOnClickListener(v->show(4));
            heading.setText("‹  "+names[page]);
        }
        if(page==9)passwordForm();
        if(page==6||page==7||page==8)request("public/user/info",null,u->{
            if(page==8)notifications(u);
            else if(page==7)finance(u);
            else invitations(u);
        });
        if(page==4){
            TextView balance=label("账户余额",16,teal);
            request("public/user/info",null,u->balance.setText("账户余额    "+money(u.optLong("balance"))));
            balance.setOnClickListener(v->show(7));
            menu("我的订单",5);menu("财务中心",7);menu("邀请好友与邀请记录",6);
            label("账号与设置",14,muted);
            menu("修改密码",9);menu("通知设置",8);menu("公告与活动",2);
            action("退出登录",false,()->{Tunnel.disconnect();unread.clear();prefs.edit().clear().apply();pending="";subs=new JSONArray();news=new JSONArray();methods=new JSONArray();getSystemService(NotificationManager.class).cancelAll();show(-1);});
        }
    }
    void brand(int size){
        ImageView mark=new ImageView(this);
        mark.setImageResource(getApplicationInfo().icon);
        mark.setContentDescription("美云");
        body.addView(mark,dp(size),dp(size));
    }
    void auth(boolean reg){
        ((ScrollView)body.getParent()).setFillViewport(true);
        body.setGravity(Gravity.CENTER_HORIZONTAL|Gravity.CENTER_VERTICAL);
        body.setPadding(dp(28),dp(36),dp(28),dp(78));
        brand(84);
        label("美云  MeiYun",18,teal).setGravity(17);
        TextView head=label(reg?"创建账号":"欢迎回来",28,ink);
        head.setGravity(17);pad(head,0,18);
        EditText email=field("邮箱地址",33),password=field("密码",129),invite=reg?field("邀请码（选填）",1):null;
        if(!reg){
            TextView forgot=label("忘记密码？",14,teal);
            forgot.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);forgot.setMinHeight(dp(48));
            forgot.setOnClickListener(v->recover(email));
        }
        action(reg?"注册并登录":"登录",true,()->{
            String mail=email.getText().toString().trim(),pwd=password.getText().toString();
            if(mail.isEmpty()||pwd.isEmpty()){toast("请填写邮箱和密码");return;}
            JSONObject data=obj("email",mail,"password",pwd);
            Runnable login=()->request("auth/login",data,d->{
                String token=d.optString("token","");
                if(token.isEmpty()){toast("未获取登录信息");return;}
                prefs.edit().putString("token",token).apply();show(0);
                if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)
                    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
            });
            if(reg)request("auth/register",obj("email",mail,"password",pwd,"invite",invite.getText().toString(),"code","","cf_token",""),d->login.run());else login.run();
        });
        TextView link=label(reg?"已有账号，去登录":"创建账号",15,teal);
        link.setGravity(17);pad(link,0,20);
        link.setOnClickListener(v->show(reg?-1:-2));
    }
    long resendAt;
    void recover(EditText loginMail){
        sheet("找回密码",dialog->{
            EditText mail=field("注册邮箱",33);
            mail.setText(loginMail.getText());
            TextView send=label("发送验证码",15,teal);
            send.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);send.setMinHeight(dp(48));
            Runnable timer=new Runnable(){public void run(){
                long left=(resendAt-SystemClock.elapsedRealtime()+999)/1000;
                send.setEnabled(left<=0);
                send.setText(left>0?left+" 秒后重新发送":"发送验证码");
                if(left>0&&dialog.isShowing())send.postDelayed(this,1000);
            }};
            send.post(timer);
            send.setOnClickListener(v->{
                String address=mail.getText().toString().trim();
                if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()){toast("请输入有效的邮箱地址");return;}
                request("common/send_code",obj("email",address,"type",2,"cf_token",""),r->{
                    resendAt=SystemClock.elapsedRealtime()+60000;timer.run();toast("验证码已发送，请查看邮箱");
                });
            });
            EditText code=field("邮箱验证码",1),pwd=field("新密码",129),repeat=field("确认新密码",129);
            action("重置密码",true,()->{
                String address=mail.getText().toString().trim(),pin=code.getText().toString().trim(),p=pwd.getText().toString();
                if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()||pin.isEmpty()||p.isEmpty()){toast("请填写邮箱、验证码和新密码");return;}
                if(!p.equals(repeat.getText().toString())){toast("两次输入的密码不一致");return;}
                request("auth/reset",obj("email",address,"code",pin,"password",p,"cf_token",""),r->{
                    dialog.dismiss();show(-1);toast("密码已重置，请重新登录");
                });
            });
        });
    }
    JSONObject obj(Object... args){
        JSONObject o=new JSONObject();try{for(int i=0;i<args.length;i+=2)o.put((String)args[i],args[i+1]);}catch(Exception e){throw new IllegalArgumentException(e);}return o;
    }
    interface Result{void accept(JSONObject o);}
    final Set<String> running=new HashSet<>();
    void request(String path,JSONObject payload,Result result){
        int current=epoch;String key=current+path;
        if(!running.add(key))return;
        String token=prefs.getString("token","");
        worker.execute(()->{
            HttpsURLConnection c=null;
            try{
                c=(HttpsURLConnection)new URL("https://api.zhanghc.top/v1/"+path).openConnection();
                c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);
                if(!token.isEmpty())c.setRequestProperty("Authorization",token);
                if(payload!=null){
                    if(path.equals("public/user/password")||path.equals("public/user/notify"))c.setRequestMethod("PUT");
                    c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
                    try(OutputStream out=c.getOutputStream()){out.write(payload.toString().getBytes("UTF-8"));}
                }
                StringBuilder buf=new StringBuilder();
                try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getResponseCode()>=400?c.getErrorStream():c.getInputStream(),"UTF-8"))){
                    String line;while((line=r.readLine())!=null)buf.append(line);
                }
                JSONObject response=new JSONObject(buf.toString());
                runOnUiThread(()->{
                    running.remove(key);if(current!=epoch)return;
                    if(response.optInt("code",-1)!=200){if(!path.startsWith("public/ticket/")||screen==3)toast(response.optString("msg","请求失败"));return;}
                    JSONObject data=response.optJSONObject("data");result.accept(data==null?new JSONObject():data);
                });
            }catch(Exception e){runOnUiThread(()->{running.remove(key);if(current==epoch&&(!path.startsWith("public/ticket/")||screen==3))toast("网络请求失败，请稍后重试");});}
            finally{if(c!=null)c.disconnect();}
        });
    }
    JSONArray rows(JSONObject o){JSONArray a=o.optJSONArray("list");return a==null?new JSONArray():a;}
    String money(long n){return String.format(Locale.CHINA,"¥ %.2f",n/100.0);}
    void support(){
        EditText title=field("问题标题",1),desc=field("描述遇到的问题",131073);desc.setMinLines(3);
        action("提交咨询",true,()->{
            String t=title.getText().toString().trim(),d=desc.getText().toString().trim();
            if(t.isEmpty()||d.isEmpty()){toast("请填写标题和描述");return;}
            request("public/ticket/",obj("title",t,"description",d),o->{toast("咨询已提交");show(3);});
        });
        label("我的咨询",19,ink);
        request("public/ticket/list?page=1&size=30",null,o->{
            JSONArray a=rows(o);if(a.length()==0)label("暂无咨询",15,muted);
            titles.clear();
            for(int i=0;i<a.length();i++){
                JSONObject t=a.optJSONObject(i);long id=t.optLong("id");
                LinearLayout parent=begin();
                TextView topic=label(t.optString("title"),17,teal);titles.put(id,topic);topic.setTag(topic.getText());
                label(t.optString("description"),15,muted).setMaxLines(2);
                label(t.optInt("status")==4?"已关闭   ›":"查看与回复   ›",13,teal);
                body.setOnClickListener(v->chat(t));body=parent;
            }
            drawBadge();
        });
    }
    TextView badge;
    Set<Long> unread=new HashSet<>();
    Map<Long,TextView> titles=new HashMap<>();
    Handler inbox=new Handler(Looper.getMainLooper());
    long opened;
    boolean visible;
    void drawBadge(){
        int count=unread.size();
        if(badge==null)return;
        badge.setText(count>9?"9+":String.valueOf(count));badge.setVisibility(count>0?View.VISIBLE:View.GONE);
        for(Map.Entry<Long,TextView> e:titles.entrySet())
            e.getValue().setText((unread.contains(e.getKey())?"新回复  ·  ":"")+e.getValue().getTag());
    }
    void scheduleInbox(long delay){
        inbox.removeCallbacks(poll);
        if(visible&&screen>=0)inbox.postDelayed(poll,delay);
    }
    long latest(JSONObject detail){
        JSONArray arr=detail.optJSONArray("follow");long last=0;
        if(arr!=null)for(int i=0;i<arr.length();i++){
            JSONObject m=arr.optJSONObject(i);
            if(m!=null&&"System".equalsIgnoreCase(m.optString("from")))last=Math.max(last,m.optLong("id",i+1));
        }
        return last;
    }
    final Runnable poll=()->{
        if(!visible||screen<0)return;
        request("public/ticket/list?page=1&size=30",null,o->{
            JSONArray arr=rows(o);
            for(int i=0;i<arr.length();i++){
                JSONObject t=arr.optJSONObject(i);long id=t.optLong("id");
                if(id<=0||opened==id)continue;
                String rev=t.optString("updated_at")+"."+t.optInt("status");
                if(t.optInt("status")==4&&!t.optString("updated_at").isEmpty()&&rev.equals(prefs.getString("rev."+id,""))){
                    if(prefs.getLong("latest."+id,0)>prefs.getLong("seen."+id,0))unread.add(id);
                    continue;
                }
                request("public/ticket/detail?id="+id+"&view=inbox",null,d->{
                    long last=latest(d);
                    prefs.edit().putString("rev."+id,rev).putLong("latest."+id,last).apply();
                    if(last>prefs.getLong("seen."+id,0)&&opened!=id)unread.add(id);
                    drawBadge();
                });
            }
            drawBadge();
        });
        scheduleInbox(30000);
    };
    void chat(JSONObject t){
        long id=t.optLong("id");
        request("public/ticket/detail?id="+id,null,first->{
            opened=id;
            Handler h=new Handler(Looper.getMainLooper());
            Dialog window=sheet(t.optString("title"),d->{
                label(t.optString("description"),15,muted);
                LinearLayout messages=column();body.addView(messages);
                EditText answer=field("输入回复",131073);
                final Runnable[] tick=new Runnable[1];
                action("发送回复",true,()->{
                    String text=answer.getText().toString().trim();
                    if(text.isEmpty()){toast("请输入回复");return;}
                    request("public/ticket/follow",obj("ticket_id",id,"from","User","type",1,"content",text),r->{
                        if(text.equals(answer.getText().toString().trim()))answer.setText("");
                        h.removeCallbacksAndMessages(null);h.post(tick[0]);
                    });
                });
                View send=body.getChildAt(body.getChildCount()-1);
                Result paint=detail->{
                    if(opened!=id||!visible)return;
                    JSONArray a=detail.optJSONArray("follow");
                    boolean ended=detail.optInt("status",t.optInt("status"))==4;
                    send.setVisibility(ended?View.GONE:View.VISIBLE);answer.setVisibility(send.getVisibility());
                    String revision=String.valueOf(a)+ended;
                    if(revision.equals(messages.getTag()))return;
                    messages.setTag(revision);messages.removeAllViews();
                    LinearLayout parent=body;body=messages;
                    if(a!=null)for(int i=0;i<a.length();i++){
                        JSONObject m=a.optJSONObject(i);boolean staff="System".equalsIgnoreCase(m.optString("from"));
                        label(staff?"客服":"我",13,muted).setGravity(staff?Gravity.START:Gravity.END);
                        TextView line=label(m.optInt("type")==2?"[图片，请在网页端查看]":m.optString("content"),15,ink);
                        box(line,staff?bg:mint);pad(line,12,10);line.setTextIsSelectable(true);
                    }
                    if(ended)label("会话已关闭",14,muted);
                    body=parent;
                    prefs.edit().putLong("seen."+id,latest(detail)).apply();
                    unread.remove(id);drawBadge();
                };
                paint.accept(first);
                tick[0]=()->{
                    if(opened!=id)return;
                    if(visible)request("public/ticket/detail?id="+id,null,paint);
                    h.postDelayed(tick[0],6000);
                };
                h.postDelayed(tick[0],6000);
            });
            window.setOnDismissListener(x->{opened=0;h.removeCallbacksAndMessages(null);scheduleInbox(1000);});
        });
    }
    void notifyOnce(String key,String title){
        NotificationManager n=getSystemService(NotificationManager.class);
        if(!n.areNotificationsEnabled()||prefs.contains(key))return;
        n.createNotificationChannel(new NotificationChannel("updates","套餐和公告",3));
        PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class).putExtra("news",true),PendingIntent.FLAG_IMMUTABLE);
        n.notify(key.hashCode(),new Notification.Builder(this,"updates").setSmallIcon(getApplicationInfo().icon).setContentTitle("美云").setContentText(title).setContentIntent(open).setAutoCancel(true).build());
        prefs.edit().putBoolean(key,true).apply();
    }
    void refresh(){
        if(screen==0){
            
            
        }else label("到期提醒",18,ink);
        request("public/user/subscribe",null,o->{
            subs=rows(o);int count=0;
            if(screen==0)connectionPanel();
            for(int i=0;i<subs.length();i++){
                JSONObject sub=subs.optJSONObject(i),plan=sub.optJSONObject("subscribe");
                long end=sub.optLong("expire_time");if(end<10000000000L)end*=1000;
                long days=(long)Math.ceil((end-System.currentTimeMillis())/86400000.0);
                boolean exp=end>0&&days<=7;
                if(screen==2&&!exp)continue;
                count++;
                String name=plan==null?"套餐":plan.optString("name");
                LinearLayout parent=begin();
                label(name,18,ink);
                String expiry=end<=0?"长期有效":days<=0?"已到期":days+" 天后到期";
                label(expiry,15,exp?0xffb64422:teal);
                if(exp)notifyOnce("expire"+sub.optLong("id")+":"+end+":"+(days<=0?0:days<=1?1:7),name+" · "+expiry);
                long total=sub.optLong("traffic"),used=sub.optLong("download")+sub.optLong("upload");
                if(total>0){
                    ProgressBar p=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
                    p.setProgressTintList(android.content.res.ColorStateList.valueOf(teal));body.addView(p);
                    p.setProgress((int)Math.min(100,used*100.0/total),true);
                    label(String.format(Locale.CHINA,"已用 %.2f / %.2f GB",used/1073741824.,total/1073741824.),14,muted);
                }
                action("续费",false,()->choose(sub,true));
                TextView remove=label("删除套餐",14,muted);
                remove.setGravity(17);remove.setMinHeight(dp(46));remove.setOnClickListener(v->removePlan(sub,name));
                body=parent;
            }
            if(count==0)label(screen==0?"暂无套餐":"近期没有套餐到期",15,muted);
            if(screen==0)action("查看套餐",true,()->show(1));
        });
        request("public/announcement/list?page=1&size=20",null,o->{
            news=o.optJSONArray("announcements");if(news==null)news=rows(o);
            label("公告与活动",19,ink);
            if(news.length()==0)label("暂无新公告",15,muted);
            for(int i=0;i<news.length();i++){
                JSONObject n=news.optJSONObject(i);String t=n.optString("title");
                if(i==0)notifyOnce("news"+n.optLong("id"),t);
                if(screen==0&&i>=2)break;
                entry(n);
                String key="read."+n.optLong("id")+"."+n.optString("content").hashCode();
                if(screen==0&&i==0&&!prefs.contains(key)&&hasWindowFocus()){
                    article(n);prefs.edit().putBoolean(key,true).apply();
                }
            }
        });
    }
    void menu(String title,int page){
        TextView row=label(title,16,ink);
        row.setGravity(Gravity.CENTER_VERTICAL);pad(row,14,15);box(row,Color.WHITE);
        row.setCompoundDrawablesWithIntrinsicBounds(0,0,getResources().getIdentifier("menu_chevron","drawable",getPackageName()),0);
        ((LinearLayout.LayoutParams)row.getLayoutParams()).topMargin=dp(4);
        row.setOnClickListener(v->show(page));
    }
    void passwordForm(){
        EditText first=field("新密码（至少 6 位）",129),second=field("再次输入新密码",129);
        action("更新密码",true,()->{
            String value=first.getText().toString();
            if(value.length()<6){toast("密码至少需要 6 位");return;}
            if(!value.equals(second.getText().toString())){toast("两次密码不一致");return;}
            request("public/user/password",obj("password",value),r->{show(4);toast("密码已更新");});
        });
    }
    void notifications(JSONObject u){
        String[] keys={"enable_balance_notify","enable_login_notify","enable_subscribe_notify","enable_trade_notify"};
        String[] names={"余额变动","账号登录","套餐提醒","交易通知"};
        Switch[] toggles=new Switch[4];
        label("账号通知",14,muted);
        for(int i=0;i<4;i++){
            Switch s=toggles[i]=new Switch(this);s.setText(names[i]);s.setTextSize(16);s.setTextColor(ink);
            s.setChecked(u.optBoolean(keys[i]));pad(s,4,14);body.addView(s,-1,-2);
        }
        action("保存通知设置",true,()->{
            JSONObject data=new JSONObject();
            try{for(int i=0;i<4;i++)data.put(keys[i],toggles[i].isChecked());}catch(JSONException ex){return;}
            request("public/user/notify",data,r->{show(8);toast("通知设置已保存");});
        });
        action("Android 系统通知",false,()->startActivity(new Intent("android.settings.APP_NOTIFICATION_SETTINGS").putExtra("android.provider.extra.APP_PACKAGE",getPackageName())));
    }
    void invitations(JSONObject u){
        String code=u.optString("refer_code","");
        if(!code.isEmpty()){
            String url="https://user.zhanghc.top/auth?invite="+Uri.encode(code);
            label("我的邀请码",14,muted);label(code,26,ink);
            action("复制邀请链接",true,()->{
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("邀请链接",url));
                if(Build.VERSION.SDK_INT<33)toast("邀请链接已复制");
            });
            action("分享给好友",false,()->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,url),"邀请好友")));
        }else label("暂无邀请码",16,muted);
        TextView count=label("邀请统计",16,teal);
        request("public/user/affiliate/count",null,d->count.setText("邀请注册  "+d.optLong("registers")+" 人     累计佣金  "+money(d.optLong("total_commission"))));
        label("邀请记录",18,ink);history(true,1);
    }
    void finance(JSONObject u){
        label("可用余额",14,muted);label(money(u.optLong("balance")),28,ink);
        label("佣金余额    "+money(u.optLong("commission")),16,teal);
        action("余额充值",true,()->request("public/portal/payment-method",null,r->{
            JSONArray a=rows(r);
            sheet("余额充值",d->{
                EditText amount=field("充值金额（元）",8194);
                RadioGroup choices=new RadioGroup(this);int selectedId=-1;
                for(int i=0;i<a.length();i++){
                    JSONObject m=a.optJSONObject(i);if(m.optInt("id")<=0)continue;
                    RadioButton b=new RadioButton(this);b.setId(View.generateViewId());b.setTag(m.optInt("id"));
                    String name=m.optString("name");boolean ali=name.contains("支付宝")||name.equalsIgnoreCase("alipay");
                    b.setText(name+(ali?"   推荐":""));b.setMinHeight(dp(50));choices.addView(b);
                    if(selectedId==-1||ali)selectedId=b.getId();
                }
                if(selectedId==-1){label("暂无可用充值方式",15,muted);return;}
                choices.check(selectedId);body.addView(choices);
                action("确认充值",true,()->{
                    long cents;
                    try{cents=new java.math.BigDecimal(amount.getText().toString()).movePointRight(2).longValueExact();
                        if(cents<=0)throw new ArithmeticException();
                    }catch(ArithmeticException|NumberFormatException e){toast("请输入大于零且最多两位小数的金额");return;}
                    Object method=choices.findViewById(choices.getCheckedRadioButtonId()).getTag();
                    d.dismiss();request("public/order/recharge",obj("amount",cents,"payment",method),o->checkout(o.optString("order_no")));
                });
            });
        }));
        label("余额明细",18,ink);history(false,1);
    }
    String dateText(JSONObject item){
        long n=item.optLong("created_at");
        if(n<=0)return item.optString("created_at","");
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.CHINA).format(new Date(n<10000000000L?n*1000:n));
    }
    void history(boolean invites,int page){
        request("public/user/"+(invites?"affiliate/list":"balance_log")+"?page="+page+"&size=20",null,o->{
            JSONArray a=rows(o);
            if(a.length()==0)label(invites?"暂无邀请记录":"暂无余额变动",15,muted);
            for(int i=0;i<a.length();i++){
                JSONObject row=a.optJSONObject(i);LinearLayout parent=begin();
                if(invites){
                    label(row.optString("email","邀请记录 #"+row.optLong("id")),16,ink);
                    if(row.has("commission"))label("佣金  "+money(row.optLong("commission")),16,teal);
                }else{
                    label(money(row.optLong("amount")),18,ink);
                    label(row.optString("description",row.optString("remark","余额变动")),15,muted);
                    if(row.has("balance"))label("余额  "+money(row.optLong("balance")),14,teal);
                }
                label(dateText(row),14,muted);body=parent;
            }
            paginate(o,page,n->history(invites,n));
        });
    }
    void paginate(JSONObject o,int page,java.util.function.IntConsumer next){
        if(page*20>=o.optLong("total"))return;
        TextView more=label("加载更多",16,teal);more.setGravity(17);more.setMinHeight(dp(48));
        more.setOnClickListener(v->{body.removeView(v);next.accept(page+1);});
    }
    void list(boolean plans){list(plans,1);}
    void list(boolean plans,int page){
        request(plans?"public/subscribe/list":"public/order/list?page="+page+"&size=20",null,o->{
            JSONArray a=rows(o);if(a.length()==0)label("暂无记录",15,muted);
            for(int i=0;i<a.length();i++){
                JSONObject item=a.optJSONObject(i);
                if(plans){
                    if(!item.optBoolean("sell",true))continue;
                    LinearLayout parent=begin();
                    label(item.optString("name"),20,ink);
                    long bytes=item.optLong("traffic");
                    if(bytes>0)label(String.format(Locale.CHINA,"%.1f GB 流量",bytes/1073741824.),14,muted);
                    label(money(item.optLong("unit_price"))+" / "+item.optString("unit_time").replace("Month","月").replace("Year","年").replace("Day","天"),18,teal);
                    String desc=clean(item.optString("description"));if(!desc.isEmpty())label(desc,15,muted).setLineSpacing(dp(4),1);
                    action("选择套餐",true,()->choose(item,false));body=parent;
                }else{
                    String no=item.optString("order_no");
                    LinearLayout parent=begin();
                    label(dateText(item),14,muted);
                    int status=item.optInt("status");
                    label(money(item.optLong("amount"))+"  ·  "+new String[]{"未知","待支付","已支付","已取消","已关闭","已完成"}[status>=1&&status<=5?status:0],17,ink);
                    TextView number=label(no+"     复制",15,teal);
                    number.setMinHeight(dp(48));
                    number.setGravity(Gravity.CENTER_VERTICAL);
                    number.setContentDescription("复制订单号 "+no);
                    number.setOnClickListener(v->{
                        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("订单号",no));
                        if(Build.VERSION.SDK_INT<33)toast("订单号已复制");
                    });
                    if(status==1)action("继续支付",true,()->request("public/order/detail?order_no="+Uri.encode(no),null,d->{
                        if(d.optInt("status")==1)checkout(no);else{show(5);toast("订单状态已更新");}
                    }));
                    body=parent;
                }
            }
            if(!plans)paginate(o,page,n->list(false,n));
        });
    }
    JSONObject selected;
    void connect(JSONObject sub){
        if(Tunnel.active!=0){
            if(Tunnel.active==sub.optLong("id"))Tunnel.disconnect();
            else toast("请先断开当前套餐");
            return;
        }
        if(sub.optString("token","").isEmpty()||sub.optLong("id")<=0){toast("订阅不可用");return;}
        selected=sub;
        Intent permission=android.net.VpnService.prepare(this);
        if(permission==null)onActivityResult(77,RESULT_OK,null);else startActivityForResult(permission,77);
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=77)return;
        if(result==RESULT_OK&&selected!=null){
            startForegroundService(new Intent(this,Tunnel.class).putExtra("id",selected.optLong("id")).putExtra("sub",selected.optString("token")));
        }else toast("尚未授权连接");
        selected=null;
    }
    void removePlan(JSONObject sub,String name){
        long id=sub.optLong("id");
        if(id<=0)return;
        if(Tunnel.active==id){toast("请先断开当前连接");return;}
        JSONObject args=obj("id",id);
        Result confirm=preview->sheet("删除套餐",dialog->{
            label(name+"   #"+id,18,ink);
            if(preview.has("deduction_amount"))label("退订预估金额  "+money(preview.optLong("deduction_amount")),16,teal);
            label("确认后此套餐将停止服务，原订阅地址将失效。",15,muted);
            TextView remove=label("确认删除",16,0xffbd273e);
            box(remove,0xffffeeee);pad(remove,12,16);remove.setGravity(17);
            remove.setOnClickListener(v->{
                dialog.dismiss();
                request("public/user/unsubscribe",args,o->{toast("套餐已删除");show(0);});
            });
        });
        JSONObject plan=sub.optJSONObject("subscribe");
        if(plan!=null&&plan.optBoolean("allow_deduction"))request("public/user/unsubscribe/pre",args,confirm);
        else confirm.accept(new JSONObject());
    }
    void routes(JSONObject sub,TextView trigger){
        long id=sub.optLong("id");
        String key="route."+id;
        Engine current=Tunnel.active==id?Tunnel.live:null;
        if(Tunnel.active==id&&current==null){toast("请等待连接完成");return;}
        trigger.setEnabled(false);
        trigger.setText("加载线路中…");
        int at=epoch;
        worker.execute(()->{
            Engine engine=current==null?new Engine(this):current;
            try{
                if(current==null)engine.open(this,sub.optString("token"));
                runOnUiThread(()->{
                    trigger.setEnabled(true);
                    trigger.setText("规则分流  ·  "+prefs.getString(key,"自动测速")+"   ›");
                    if(at!=epoch||isFinishing()){if(current==null)engine.close();return;}
                    ExecutorService tests=Executors.newFixedThreadPool(4);
                    Dialog dialog=sheet("规则分流 · 选择线路",d->{
                        ArrayList<Runnable> jobs=new ArrayList<>();
                        action("全部测速",true,()->jobs.forEach(Runnable::run));
                        for(String n:engine.names){
                            LinearLayout row=new LinearLayout(this);
                            row.setGravity(16);
                            body.addView(row);
                            TextView title=new TextView(this);
                            title.setText((n.equals(prefs.getString(key,engine.names.get(0)))?"✓  ":"")+n);
                            title.setTextSize(16);title.setTextColor(ink);pad(title,0,16);
                            row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
                            TextView ms=new TextView(this);
                            ms.setText("测速");ms.setGravity(17);ms.setTextColor(teal);
                            ms.setContentDescription("测试 "+n);
                            row.addView(ms,dp(86),dp(52));
                            Runnable job=()->{
                                if(!ms.isEnabled())return;
                                ms.setEnabled(false);ms.setText("测试中");
                                tests.execute(()->{
                                    int value;
                                    try{value=engine.delay(n);}catch(Exception e){value=-1;}
                                    int result=value;
                                    runOnUiThread(()->{
                                        ms.setText(result>0?result+" ms":"失败");
                                        ms.setTextColor(result>0?0xff08775b:0xffb44332);
                                        ms.setEnabled(true);
                                    });
                                });
                            };
                            jobs.add(job);ms.setOnClickListener(v->job.run());
                            title.setOnClickListener(v->{
                                title.setEnabled(false);
                                worker.execute(()->{
                                    try{
                                        if(current!=null)engine.select(n);
                                        runOnUiThread(()->{
                                            if(epoch!=at)return;
                                            prefs.edit().putString(key,n).apply();
                                            trigger.setText("线路  ·  "+n+"   ›");d.dismiss();
                                        });
                                    }catch(Exception e){runOnUiThread(()->{title.setEnabled(true);toast("切换失败");});}
                                });
                            });
                        }
                    });
                    dialog.setOnDismissListener(x->{tests.shutdownNow();if(current==null)engine.close();});
                });
            }catch(Exception e){
                if(current==null)engine.close();
                runOnUiThread(()->{trigger.setEnabled(true);trigger.setText("重新加载线路   ›");toast("无法读取线路，请检查订阅");});
            }
        });
    }
    String planName(JSONObject item){
        JSONObject p=item.optJSONObject("subscribe");
        return p==null?"套餐":p.optString("name","套餐");
    }
    void connectionPanel(){
        ArrayList<JSONObject> usable=new ArrayList<>();
        long active=Tunnel.active,preferred=active!=0?active:prefs.getLong("preferredPlan",0);
        JSONObject choice=null;
        for(int i=0;i<subs.length();i++){
            JSONObject item=subs.optJSONObject(i);
            long end=item.optLong("expire_time"),id=item.optLong("id");
            if(end<10000000000L)end*=1000;
            if(id<=0||id!=active&&(item.optString("token").isEmpty()||end>0&&end<=System.currentTimeMillis()||item.optInt("status")==3))continue;
            usable.add(item);
            if(choice==null||id==preferred)choice=item;
        }
        if(active!=0&&(choice==null||choice.optLong("id")!=active)){
            action("断开当前连接",true,()->{Tunnel.disconnect();show(0);});return;
        }
        if(choice!=null)hero(planName(choice),choice,usable);
    }
    void hero(String name,JSONObject sub,ArrayList<JSONObject> usable){
        LinearLayout parent=begin();
        GradientDrawable paint=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff142943,0xff2453aa});
        paint.setCornerRadius(dp(24));body.setBackground(paint);pad(body,20,21);
        TextView switcher=label(usable.size()>1?"当前套餐      切换套餐  ›":"当前套餐",15,0xffbce7ff);
        if(usable.size()>1){
            switcher.setMinHeight(dp(48));
            switcher.setOnClickListener(v->{
                if(Tunnel.active!=0){toast("请先断开连接再切换套餐");return;}
                sheet("选择套餐",d->{
                    for(JSONObject item:usable){
                        long id=item.optLong("id");
                        action(planName(item)+"  #"+id+(item==sub?"  ✓":""),item==sub,()->{
                            d.dismiss();
                            if(Tunnel.active!=0){toast("请先断开连接");return;}
                            prefs.edit().putLong("preferredPlan",id).apply();show(0);
                        });
                    }
                });
            });
        }
        label(name,24,Color.WHITE);
        TextView button=label("未连接",16,ink);box(button,0xffe0f7ff);pad(button,12,14);button.setGravity(17);
        button.setOnClickListener(v->connect(sub));
        TextView route=label("线路  ·  "+prefs.getString("route."+sub.optLong("id"),"自动测速")+"   ›",16,Color.WHITE);
        route.setGravity(17);route.setMinHeight(dp(52));
        route.setOnClickListener(v->routes(sub,route));
        GradientDrawable base=new GradientDrawable();base.setColor(0xffe0f7ff);base.setCornerRadius(dp(12));
        GradientDrawable fill=new GradientDrawable();fill.setColor(0xff72edbb);fill.setCornerRadius(dp(12));
        ClipDrawable clip=new ClipDrawable(fill,Gravity.LEFT,ClipDrawable.HORIZONTAL);
        button.setBackground(new LayerDrawable(new Drawable[]{base,clip}));
        button.post(new Runnable(){
            android.animation.ObjectAnimator motion;
            int last=-1;
            public void run(){
                if(!button.isAttachedToWindow())return;
                boolean mine=Tunnel.active==sub.optLong("id",-1);
                int level=!mine?0:Tunnel.live==null?4500:10000;
                if(level!=last){
                    last=level;
                    button.setText(level==0?"未连接":level==10000?"已连接":"连接中");
                    button.setContentDescription(mine?"点击断开":"点击连接");
                    if(motion!=null)motion.cancel();
                    motion=android.animation.ObjectAnimator.ofInt(clip,"level",clip.getLevel(),level);
                    motion.setDuration(380);motion.start();
                }
                button.postDelayed(this,180);
            }
        });
        body=parent;
    }
    String clean(String raw){
        try{raw=new JSONObject(raw).optString("description",raw);}catch(JSONException ignored){}
        raw=raw.replace("\\n","\n").replace("\r","").replaceAll("(?i)<br\\s*/?>","\n");
        StringBuilder out=new StringBuilder();
        for(String line:raw.split("\n")){
            String v=line.trim().replaceFirst("^>\\s*","").replaceFirst("^#{1,6}\\s*","");
            if(v.isEmpty()||v.matches("[-| :]+")||v.startsWith("!["))continue;
            v=v.replaceAll("\\[([^\\]]+)\\]\\((https?://[^)]+)\\)","$1  $2")
               .replace("**","").replace("\u0060","").replaceAll("^\\||\\|$","").replace("|","  ·  ");
            out.append(android.text.Html.fromHtml(v,0).toString().trim()).append("\n");
        }
        return out.toString().trim();
    }
    Dialog sheet(String title,java.util.function.Consumer<Dialog> render){
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        LinearLayout page=body;
        body=column();pad(body,22,18);box(body,Color.WHITE);
        ScrollView scroll=new ScrollView(this);scroll.addView(body);
        TextView header=label(title,21,ink);header.setLineSpacing(dp(3),1);
        render.accept(dialog);
        action("关闭",false,dialog::dismiss);
        body=page;
        dialog.setContentView(scroll);
        Window w=dialog.getWindow();w.setGravity(Gravity.BOTTOM);
        w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        w.setDimAmount(.36f);dialog.show();w.setLayout(-1,-2);
        scroll.setTranslationY(dp(60));scroll.animate().translationY(0).setDuration(250);
        return dialog;
    }
    void article(JSONObject n){
        sheet(clean(n.optString("title")),d->{
            TextView t=label(clean(n.optString("content")),16,ink);
            t.setLineSpacing(dp(7),1);android.text.util.Linkify.addLinks(t,android.text.util.Linkify.WEB_URLS);
            t.setLinkTextColor(teal);
        });
    }
    void entry(JSONObject n){
        String title=clean(n.optString("title"));
        boolean promo=title.matches(".*(优惠|折扣|活动|奖励|邀请|特惠).*");
        LinearLayout parent=begin();
        label(promo?"优惠活动":"服务公告",13,promo?0xffad571e:teal);
        label(title,17,ink);
        body.setOnClickListener(v->article(n));body=parent;
    }
    LinearLayout begin(){
        LinearLayout parent=body;body=column();parent.addView(body);
        ((LinearLayout.LayoutParams)body.getLayoutParams()).topMargin=dp(12);
        pad(body,16,10);box(body,Color.WHITE);return parent;
    }
    void choose(JSONObject plan,boolean renew){
        request("public/portal/payment-method",null,o->{
            JSONArray a=rows(o);
            if(a.length()==0){toast("暂无可用支付方式");return;}
            JSONObject brief=renew?plan.optJSONObject("subscribe"):plan;
            if(brief==null){toast("请刷新套餐信息");return;}
            sheet(renew?"确认续费":"确认订单",dialog->{
                label(brief.optString("name")+"   /   1 个周期",15,muted);
                label(money(brief.optLong("unit_price")),30,ink);
                RadioGroup group=new RadioGroup(this);
                int preferred=-1;
                for(int i=0;i<a.length();i++){
                    JSONObject m=a.optJSONObject(i);
                    String name=m.optString("name").replace("Balance","账户余额");
                    boolean ali=name.contains("支付宝")||name.equalsIgnoreCase("alipay");
                    if(ali)preferred=i;
                    RadioButton r=new RadioButton(this);r.setId(i+1);r.setText(name);
                    r.setTextColor(ink);r.setTextSize(16);r.setMinHeight(dp(52));
                    r.setButtonTintList(android.content.res.ColorStateList.valueOf(ali?0xff1765db:teal));
                    group.addView(r,-1,-2);
                }
                if(preferred>=0)label("推荐使用支付宝",14,0xff1765db);
                body.addView(group);
                TextView hint=label("",14,muted);
                group.setOnCheckedChangeListener((g,id)->{
                    for(int j=0;j<g.getChildCount();j++)box(g.getChildAt(j),j+1==id?0xffedf5ff:Color.WHITE);
                    hint.setText(a.optJSONObject(id-1).optString("name").contains("微信")?"微信可能需要扫码或在微信内打开链接。":"");
                    hint.setVisibility(hint.length()==0?View.GONE:View.VISIBLE);
                });
                group.check(Math.max(0,preferred)+1);
                action("确认支付",true,()->{
                    long method=a.optJSONObject(group.getCheckedRadioButtonId()-1).optLong("id");
                    JSONObject data=obj(renew?"user_subscribe_id":"subscribe_id",plan.optLong("id"),"payment",method,"quantity",1,"coupon","");
                    dialog.dismiss();
                    request("public/order/"+(renew?"renewal":"purchase"),data,r->checkout(r.optString("order_no")));
                });
            });
        });
    }
    void checkout(String no){
        if(no.isEmpty()){toast("未取得订单号");return;}
        pending=no;prefs.edit().putString("order",no).apply();
        request("public/portal/order/checkout",obj("orderNo",no,"returnUrl","https://user.zhanghc.top/dashboard"),r->{
            if("balance".equals(r.optString("type"))){check(3);return;}
            Uri url=Uri.parse(r.optString("checkout_url"));
            Intent pay=new Intent(Intent.ACTION_VIEW,url);
            String scheme=url.getScheme();
            if("weixin".equals(scheme))pay.setPackage("com.tencent.mm");
            else if("alipays".equals(scheme)||"alipay".equals(scheme))pay.setPackage("com.eg.android.AlipayGphone");
            else if(!"https".equals(scheme)||url.getHost()==null){toast("此支付链接无法打开，请从订单页重试");return;}
            try{startActivity(pay);paying=true;}catch(Exception e){toast("请安装对应支付应用或浏览器");}
        });
    }
    protected void onPause(){visible=false;inbox.removeCallbacks(poll);super.onPause();}
    protected void onResume(){super.onResume();visible=true;scheduleInbox(1200);if(paying){paying=false;check(3);}}
    void check(int retries){
        int current=epoch;
        request("public/order/detail?order_no="+Uri.encode(pending),null,r->{
            int status=r.optInt("status");
            if(status==1&&retries>0){root.postDelayed(()->{if(current==epoch)check(retries-1);},2000);return;}
            if(status==2||status==5||status==3||status==4){
                pending="";prefs.edit().remove("order").apply();show(0);
                toast(status==2||status==5?"支付成功":"订单已结束");
            }else toast("尚未确认到账，请稍后查询订单");
        });
    }
}
