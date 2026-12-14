$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force out/qa | Out-Null
$mock=@'
    boolean paid;
    void request(String path,JSONObject payload,Result result){
        JSONObject response=obj("list",new JSONArray());
        boolean rotate=getIntent().getBooleanExtra("rotate",false);
        switch(path){
            case "public/user/info":response=obj("balance",250,"refer_code","QA","enable_login_notify",true);break;
            case "public/order/list?page=1&size=20":
                response=obj("list",new JSONArray().put(obj("order_no","qa","status",paid?2:1,"amount",150)).put(obj("order_no","done","status",5,"amount",250)));break;
            case "public/user/affiliate/list?page=1&size=20":
                response=obj("list",new JSONArray().put(obj("email","qa@example.com","commission",50)));break;
            case "public/user/balance_log?page=1&size=20":
                response=obj("list",new JSONArray().put(obj("amount",250,"description","测试充值")));break;
            case "public/user/subscribe":
                JSONObject sub=obj("id",49,"token",paid&&rotate?"new":"old",
                    "expire_time",System.currentTimeMillis()+(paid?2592000000L:-86400000L),
                    "subscribe",obj("name","QA","unit_price",1));
                response=obj("list",new JSONArray().put(sub));break;
            case "public/portal/payment-method":
                response=obj("list",new JSONArray().put(obj("id",1,"name","Balance")));break;
            case "public/order/renewal":
                if(payload.optInt("user_subscribe_id")!=49||payload.optInt("quantity")!=1||
                    payload.optInt("payment")!=1||!"".equals(payload.optString("coupon",null)))throw new AssertionError();
                response=obj("order_no","qa");break;
            case "public/portal/order/checkout":
                if(!"qa".equals(payload.optString("orderNo")))throw new AssertionError();
                response=obj("type","balance");break;
            case "public/order/detail?order_no=qa":
                paid=true;response=obj("status",rotate?5:2);break;
        }
        JSONObject data=response;
        root.post(()->result.accept(data));
    }
'@
$m=Get-Content MainActivity.java -Raw
$m=$m.Replace('void request(String path,',$mock+[Environment]::NewLine+'void unusedRequest(String path,').Replace('show(prefs.contains("token")','show(true')
$e=Get-Content Engine.java -Raw
$e=$e.Replace('start(context,read(c));','android.util.Log.i("MeiQA","fixture="+("new".equals(token)?"new":"old".equals(token)?"old":"unexpected"));start(context,"proxies:\n  - {name: localQA, type: socks5, server: 127.0.0.1, port: 9}\n");')
$m | Set-Content out/qa/MainActivity.java
$e | Set-Content out/qa/Engine.java
(Get-Content AndroidManifest.xml -Raw).Replace('package="top.zhanghc.meiyun"','package="top.zhanghc.meiyun.qa"').Replace('android:name=".','android:name="top.zhanghc.meiyun.').Replace('android:label="美云"','android:label="MeiQA"') | Set-Content out/qa/AndroidManifest.xml
$build=(Get-Content build.ps1 -Raw).Replace('Set-Location $PSScriptRoot','').Replace('out/','out/qa/').Replace('--output out ','--output out/qa ').Replace('-C out classes.dex','-C out/qa classes.dex').Replace('MainActivity.java Tunnel.java Engine.java','out/qa/MainActivity.java Tunnel.java out/qa/Engine.java').Replace('--manifest AndroidManifest.xml','--manifest out/qa/AndroidManifest.xml').Replace('../MeiYun-0.10.apk','out/qa/test.apk')
. ([scriptblock]::Create($build))
& "$sdk/platform-tools/adb.exe" -s emulator-5554 install -r out/qa/test.apk
