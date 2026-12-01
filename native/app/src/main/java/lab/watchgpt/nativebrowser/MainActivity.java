package lab.watchgpt.nativebrowser;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.RenderProcessGoneDetail;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private WebView web;
    private TextView status;
    private LinearLayout controls;
    private PermissionRequest pendingMic;
    private boolean usable = true;
    private static final String HOME = "https://chatgpt.com/";
    private static final String TEST = "워치 GPT 연결 시험입니다. 이 문장이 보이면 연결 성공입니다.";
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void note(String s){if(status!=null)status.setText(s);}
    private boolean official(Uri u){
        if(u==null || !"https".equalsIgnoreCase(u.getScheme()) || u.getUserInfo()!=null || (u.getPort()!=-1 && u.getPort()!=443))return false;
        String h=u.getHost();
        return "chatgpt.com".equalsIgnoreCase(h)||"www.chatgpt.com".equalsIgnoreCase(h)
                ||"auth.openai.com".equalsIgnoreCase(h)||"auth0.openai.com".equalsIgnoreCase(h)
                ||"login.openai.com".equalsIgnoreCase(h);
    }
    private boolean chatOrigin(Uri u){return official(u)&&("chatgpt.com".equalsIgnoreCase(u.getHost())||"www.chatgpt.com".equalsIgnoreCase(u.getHost()));}
    private boolean inConversation(){
        if(!usable||web==null||web.getUrl()==null)return false;
        Uri u=Uri.parse(web.getUrl());
        String p=u.getPath();
        return chatOrigin(u)&&p!=null&&p.matches("/(?:g/[A-Za-z0-9_-]+/)?c/[A-Za-z0-9_-]+/?");
    }
    private Button button(String title,Runnable action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(12);b.setMinHeight(dp(40));
        b.setPadding(dp(2),0,dp(2),0);b.setOnClickListener(v->action.run());return b;
    }
    private void row(LinearLayout parent, String[] names,Runnable[] actions){
        LinearLayout line=new LinearLayout(this);line.setOrientation(LinearLayout.HORIZONTAL);
        for(int i=0;i<names.length;i++)line.addView(button(names[i],actions[i]),new LinearLayout.LayoutParams(0,dp(42),1));
        parent.addView(line,new LinearLayout.LayoutParams(-1,-2));
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.rgb(16,21,27));
        boolean round=getResources().getConfiguration().isScreenRound();
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER);header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(round?24:6),0,dp(round?24:6),0);
        status=new TextView(this);status.setGravity(Gravity.CENTER);status.setTextColor(Color.WHITE);status.setTextSize(11);status.setMaxLines(2);
        header.addView(status,new LinearLayout.LayoutParams(-1,-2));
        controls=new LinearLayout(this);controls.setOrientation(LinearLayout.VERTICAL);
        row(controls,new String[]{"시험 입력","전송"},new Runnable[]{this::insertTest,this::sendVisible});
        row(controls,new String[]{"녹음","종료"},new Runnable[]{()->micClick(false),()->micClick(true)});
        header.addView(controls);
        row(header,new String[]{"홈","도구 접기/열기"},new Runnable[]{()->{if(usable)web.loadUrl(HOME);},()->controls.setVisibility(controls.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE)});
        root.addView(header,new LinearLayout.LayoutParams(-1,-2));
        try{
            web=new WebView(this);
            web.setBackgroundColor(Color.rgb(16,21,27));
            root.addView(web,new LinearLayout.LayoutParams(-1,0,1));
            WebSettings w=web.getSettings();
            w.setJavaScriptEnabled(true);w.setDomStorageEnabled(true);
            w.setAllowFileAccess(false);w.setAllowContentAccess(false);
            w.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            w.setSupportMultipleWindows(false);
            w.setJavaScriptCanOpenWindowsAutomatically(false);
            WebView.setWebContentsDebuggingEnabled(false);
            web.setWebViewClient(new WebViewClient(){
                @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){
                    if(!request.isForMainFrame())return false;
                    Uri u=request.getUrl();
                    if(official(u))return false;
                    note("외부 로그인/링크 차단. 공식 브라우저에서 이용하세요.");
                    new AlertDialog.Builder(MainActivity.this).setMessage("이 링크는 전용 앱 안에서 열지 않습니다. 기본 브라우저에서 열까요? 로그인 상태는 공유되지 않을 수 있습니다.")
                        .setNegativeButton("취소",null).setPositiveButton("브라우저 열기",(d,b)->{if("https".equalsIgnoreCase(u.getScheme()))try{startActivity(new Intent(Intent.ACTION_VIEW,u));}catch(Exception ignored){note("외부 브라우저 없음");}}).show();
                    return true;
                }
                @Override public void onPageFinished(WebView v,String url){
                    note(inConversation()?"기존 채팅방 감지 · 시험 입력 가능":"공식 ChatGPT · 로그인 후 기존 채팅방 선택");
                }
                @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
                    usable=false;((LinearLayout)v.getParent()).removeView(v);v.destroy();web=null;
                    note("브라우저 중단 · 앱을 닫고 재실행");return true;
                }
            });
            web.setWebChromeClient(new WebChromeClient(){
                @Override public void onPermissionRequest(PermissionRequest request){
                    runOnUiThread(()->{
                        if(!chatOrigin(request.getOrigin())){request.deny();return;}
                        boolean audio=false;
                        for(String resource:request.getResources())if(PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource))audio=true;
                        if(!audio){request.deny();return;}
                        if(pendingMic!=null){request.deny();return;}
                        pendingMic=request;
                        new AlertDialog.Builder(MainActivity.this).setMessage("공식 ChatGPT 사이트에 마이크 사용을 허용할까요?")
                            .setNegativeButton("거부",(d,b)->resolveMic(false))
                            .setPositiveButton("허용",(d,b)->{
                                if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)resolveMic(true);
                                else requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},42);
                            }).setOnCancelListener(d->resolveMic(false)).show();
                    });
                }
                @Override public void onPermissionRequestCanceled(PermissionRequest request){if(pendingMic==request)pendingMic=null;}
            });
            setContentView(root);note("공식 ChatGPT 연결 중");web.loadUrl(HOME);
        }catch(Exception e){usable=false;setContentView(root);note("이 기기에서 WebView 실행 실패: "+e.getClass().getSimpleName());}
    }
    private void resolveMic(boolean allow){
        PermissionRequest p=pendingMic;pendingMic=null;if(p==null)return;
        try{if(allow&&chatOrigin(p.getOrigin()))p.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});else p.deny();}catch(Exception ignored){}
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);if(code==42)resolveMic(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED);
    }
    private void act(String js){
        if(!inConversation()){note("로그인 후 기존 채팅방을 먼저 열어주세요.");return;}
        web.evaluateJavascript("(function(){try{if(location.origin!=='https://chatgpt.com'&&location.origin!=='https://www.chatgpt.com')return '공식 사이트 아님';if(!/^\\/(?:g\\/[\\w-]+\\/)?c\\/[\\w-]+\\/?$/.test(location.pathname))return '기존 채팅방 아님';"+js+"}catch(e){return '화면 제어 실패';}})()",result->{
            try{Object value=new org.json.JSONTokener(result).nextValue();note(String.valueOf(value));}catch(Exception e){note("화면 제어 결과 확인 불가");}
        });
    }
    private static final String VISIBLE="const visible=e=>!!(e&&e.getClientRects().length&&!e.disabled&&e.getAttribute('aria-disabled')!=='true'&&getComputedStyle(e).visibility!=='hidden');";
    private static final String EDITOR="const p=document.querySelector('#prompt-textarea');if(!visible(p)||!(p.isContentEditable||p.tagName==='TEXTAREA'))return '공식 입력창을 찾지 못함';";
    private void insertTest(){
        act(VISIBLE+EDITOR+"if((p.value||p.innerText||'').trim())return '기존 입력 내용이 있어 중단';p.focus();const ok=document.execCommand('insertText',false,"+JSONObject.quote(TEST)+");return ok?'시험 문장 입력 요청 · 화면 확인':'입력 실패 · 직접 입력 필요';");
    }
    private void sendVisible(){
        new AlertDialog.Builder(this).setMessage("현재 공식 ChatGPT 입력창에 보이는 문장을 이 채팅방으로 전송할까요?")
            .setNegativeButton("취소",null).setPositiveButton("전송",(d,b)->act(VISIBLE+EDITOR+"if(!(p.value||p.innerText||'').trim())return '입력창이 비어 있음';const s=document.querySelector('button[data-testid=\"send-button\"]');if(!visible(s))return '전송 버튼을 찾지 못함';s.click();return '전송 버튼 클릭 요청 · 답변은 공식 화면에서 확인';")).show();
    }
    private void micClick(boolean stop){
        String labels=stop?"['stop dictation','stop recording','confirm dictation','finish dictation','녹음 종료','받아쓰기 종료','음성 입력 종료']":"['dictate','dictation','start dictation','voice input','받아쓰기','음성 입력','녹음 시작']";
        act(VISIBLE+"const labels="+labels+";const list=[...document.querySelectorAll('button')].filter(b=>visible(b)&&[b.getAttribute('aria-label'),b.getAttribute('title')].some(x=>x&&labels.includes(x.trim().toLowerCase())));if(list.length!==1)return '공식 녹음 버튼 식별 불가 · 화면에서 직접 조작';list[0].click();return '공식 녹음 버튼 클릭 요청 · 화면 확인';");
    }
    @Override public void onBackPressed(){if(usable&&web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
    @Override protected void onDestroy(){resolveMic(false);if(web!=null){web.stopLoading();web.destroy();web=null;}super.onDestroy();}
}
