package com.shubham.nova;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.hardware.camera2.CameraManager;
import android.media.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.*;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

public class MainActivity extends Activity {
  static final String[] MODELS = {"gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-2.5-flash"};
  static final String[] VOICES = {"Aoede", "Kore"};
  static final String TTS_MODEL = "gemini-3.8-flash-lite-tts";
  static final String SYSTEM = "You are Nova, a female assistant made by developer Shubham Revatkar. Reply in short Hinglish. "
    + "Return only JSON {\"say\":\"\",\"action\":\"\",\"target\":\"\",\"text\":\"\"}. action is one of: none, youtube (target=song), "
    + "stop, open (target=app name), call (target=contact), sms, whatsapp (target=contact, text=message), share_text (target=app, text), "
    + "share_file (target=app), email (target=address, text=body), alarm (target=HH:MM 24h), web (text=query, for weather/news/live facts), "
    + "torch_on, torch_off, volume_up, volume_down, home, back, notifications, settings. For coding requests use none and put full code in text.";
  SharedPreferences pref; TextView log; EditText input; TextToSpeech tts; AudioTrack track;
  SpeechRecognizer ears; String shareApp; final JSONArray history = new JSONArray(); volatile int turn;

  @Override public void onCreate(Bundle b) {
    super.onCreate(b);
    pref = getSharedPreferences("j", 0);
    tts = new TextToSpeech(this, s -> { if (s == TextToSpeech.SUCCESS) tts.setLanguage(new Locale("hi", "IN")); });
    FrameLayout root = new FrameLayout(this); root.setBackgroundColor(Color.BLACK);
    ImageView bg = new ImageView(this); bg.setImageResource(R.drawable.bg); bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
    root.addView(bg);
    add(root, "⚙", Gravity.TOP | Gravity.START, 30, v -> settings());
    add(root, "▦", Gravity.TOP | Gravity.END, 30, v -> permissions());
    String[][] side = {{"Call", "call "}, {"WhatsApp", "whatsapp "}, {"YouTube", "youtube par bajao "}, {"Alarm", "alarm lagao "},
      {"Weather", "aaj ka mausam "}, {"News", "aaj ki news"}, {"Files", "file bhejo whatsapp par"}, {"Code", "code likho "}};
    for (int i = 0; i < side.length; i++) {
      String cmd = side[i][1];
      add(root, side[i][0], (i < 4 ? Gravity.START : Gravity.END) | Gravity.TOP, 130 + (i % 4) * 75, v -> { input.setText(cmd); input.setSelection(cmd.length()); });
    }
    LinearLayout bottom = new LinearLayout(this); bottom.setOrientation(1); bottom.setBackgroundColor(0xCC021020);
    ScrollView scroll = new ScrollView(this); log = new TextView(this); log.setTextColor(Color.WHITE); log.setTextIsSelectable(true);
    log.setPadding(24, 12, 24, 12); log.setText("Namaste Sir! Pehle ⚙ me API key daaliye.\nDeveloper: Shubham Revatkar");
    scroll.addView(log); bottom.addView(scroll, -1, dp(130));
    LinearLayout row = new LinearLayout(this);
    input = new EditText(this); input.setHint("Yahan type karo…"); input.setTextColor(Color.WHITE); input.setHintTextColor(Color.GRAY);
    row.addView(input, new LinearLayout.LayoutParams(0, -2, 1));
    Button mic = new Button(this); mic.setText("🎤"); mic.setOnClickListener(v -> listen()); row.addView(mic, dp(60), -2);
    Button send = new Button(this); send.setText("➤"); send.setOnClickListener(v -> { String s = input.getText().toString().trim(); if (!s.isEmpty()) { input.setText(""); ask(s); } });
    row.addView(send, dp(60), -2); bottom.addView(row);
    root.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    root.setFitsSystemWindows(true); setContentView(root);
    permissionsRequest();
  }
  int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
  void add(FrameLayout r, String t, int g, int top, View.OnClickListener c) {
    Button b = new Button(this); b.setText(t); b.setTextSize(11); b.setAllCaps(false); b.setTextColor(Color.CYAN);
    b.setBackgroundColor(0xAA03203A); b.setOnClickListener(c);
    FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(76), dp(48), g); p.setMargins(dp(6), dp(top), dp(6), 0); r.addView(b, p);
  }
  void permissionsRequest() { requestPermissions(new String[]{"android.permission.RECORD_AUDIO", "android.permission.READ_CONTACTS", "android.permission.CALL_PHONE"}, 1); }
  void permissions() {
    new AlertDialog.Builder(this).setItems(new String[]{"App permissions", "Accessibility on karo (auto send, home, back)"}, (d, i) -> {
      if (i == 0) permissionsRequest(); else go(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
    }).show();
  }
  void settings() {
    LinearLayout l = new LinearLayout(this); l.setOrientation(1);
    EditText key = new EditText(this); key.setHint("Gemini API key"); key.setInputType(129); key.setText(pref.getString("key", "")); l.addView(key);
    Spinner m = spin(l, MODELS, pref.getString("model", MODELS[0])), v = spin(l, VOICES, pref.getString("voice", VOICES[0]));
    CheckBox fast = new CheckBox(this); fast.setText("Fast voice (phone ki awaaz)"); fast.setChecked(pref.getBoolean("fast", false)); l.addView(fast);
    new AlertDialog.Builder(this).setTitle("Settings").setView(l).setPositiveButton("Save", (d, i) -> pref.edit().putString("key", key.getText().toString().trim())
      .putString("model", (String) m.getSelectedItem()).putString("voice", (String) v.getSelectedItem()).putBoolean("fast", fast.isChecked()).apply()).show();
  }
  Spinner spin(LinearLayout l, String[] items, String sel) {
    Spinner s = new Spinner(this); s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items));
    s.setSelection(Math.max(0, Arrays.asList(items).indexOf(sel))); l.addView(s); return s;
  }
  void listen() {
    hush();
    if (!SpeechRecognizer.isRecognitionAvailable(this)) { show("Google speech service on kijiye."); return; }
    if (checkSelfPermission("android.permission.RECORD_AUDIO") != 0) { permissionsRequest(); return; }
    if (ears != null) ears.destroy();
    ears = SpeechRecognizer.createSpeechRecognizer(this);
    ears.setRecognitionListener(new RecognitionListener() {
      public void onResults(Bundle r) { ArrayList<String> a = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); if (a != null && !a.isEmpty()) ask(a.get(0)); }
      public void onError(int e) { show("Sunai nahi diya, mic dobara dabaiye (" + e + ")"); }
      public void onReadyForSpeech(Bundle p) { show("Sun rahi hoon…"); }
      public void onBeginningOfSpeech() {} public void onRmsChanged(float f) {} public void onBufferReceived(byte[] x) {}
      public void onEndOfSpeech() {} public void onPartialResults(Bundle x) {} public void onEvent(int a, Bundle x) {}
    });
    ears.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN"));
  }
  void show(String s) { log.setText(s); }
  JSONObject post(String model, JSONObject body) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent").openConnection();
    c.setConnectTimeout(10000); c.setReadTimeout(60000); c.setDoOutput(true);
    c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", pref.getString("key", ""));
    try (OutputStream o = c.getOutputStream()) { o.write(body.toString().getBytes("UTF-8")); }
    int code = c.getResponseCode();
    try (InputStream in = code < 300 ? c.getInputStream() : c.getErrorStream()) {
      ByteArrayOutputStream out = new ByteArrayOutputStream(); byte[] buf = new byte[8192]; int n;
      while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
      if (code >= 300) throw new IOException("API error " + code + ": " + out.toString("UTF-8"));
      return new JSONObject(out.toString("UTF-8"));
    }
  }
  static JSONObject msg(String role, String text) throws JSONException { return new JSONObject().put("role", role).put("parts", new JSONArray().put(new JSONObject().put("text", text))); }
  static String textOf(JSONObject r) throws JSONException {
    JSONArray p = r.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts");
    StringBuilder s = new StringBuilder(); for (int i = 0; i < p.length(); i++) s.append(p.getJSONObject(i).optString("text")); return s.toString();
  }
  void ask(String q) {
    hush(); int my = turn; show("Aap: " + q + "\n…");
    new Thread(() -> {
      try {
        String model = pref.getString("model", MODELS[0]);
        history.put(msg("user", q)); while (history.length() > 9) history.remove(0);
        String raw = textOf(post(model, new JSONObject().put("systemInstruction", msg("user", SYSTEM)).put("contents", history)
          .put("generationConfig", new JSONObject().put("responseMimeType", "application/json"))));
        history.put(msg("model", raw));
        JSONObject a = new JSONObject(raw);
        if (a.optString("action").equals("web")) {
          String ans = textOf(post(model, new JSONObject().put("contents", new JSONArray().put(msg("user", "Short Hinglish jawab: " + a.optString("text"))))
            .put("tools", new JSONArray().put(new JSONObject().put("google_search", new JSONObject())))));
          a = new JSONObject().put("say", ans).put("action", "none");
        }
        JSONObject f = a;
        runOnUiThread(() -> {
          if (my != turn) return;
          String extra = f.optString("action").equals("none") ? f.optString("text") : "";
          show(f.optString("say") + "\n" + extra); speak(f.optString("say"), my); act(f.optString("action"), f.optString("target"), f.optString("text"));
        });
      } catch (Exception e) { runOnUiThread(() -> show("Dikkat: " + e.getMessage())); }
    }).start();
  }
  void hush() { turn++; tts.stop(); if (track != null) { track.release(); track = null; } }
  void speak(String s, int my) {
    if (pref.getBoolean("fast", false)) { tts.speak(s, 0, null, "j"); return; }
    new Thread(() -> {
      try {
        JSONObject voice = new JSONObject().put("voiceConfig", new JSONObject().put("prebuiltVoiceConfig", new JSONObject().put("voiceName", pref.getString("voice", VOICES[0]))));
        JSONObject r = post(TTS_MODEL, new JSONObject().put("contents", new JSONArray().put(msg("user", s)))
          .put("generationConfig", new JSONObject().put("responseModalities", new JSONArray().put("AUDIO")).put("speechConfig", voice)));
        byte[] pcm = Base64.decode(r.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getJSONObject("inlineData").getString("data"), 0);
        runOnUiThread(() -> {
          if (my != turn) return;
          track = new AudioTrack(AudioManager.STREAM_MUSIC, 24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT, pcm.length, AudioTrack.MODE_STATIC);
          track.write(pcm, 0, pcm.length); track.play();
        });
      } catch (Exception e) { runOnUiThread(() -> { if (my == turn) tts.speak(s, 0, null, "j"); }); }
    }).start();
  }
  String number(String name) {
    if (name.matches("[+0-9 ]{7,}")) return name.replace(" ", "");
    if (checkSelfPermission("android.permission.READ_CONTACTS") != 0) return null;
    Uri u = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(name));
    try (Cursor c = getContentResolver().query(u, new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null)) {
      return c != null && c.moveToFirst() ? c.getString(0).replaceAll("[^+0-9]", "") : null;
    }
  }
  String pack(String name) {
    Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
    for (android.content.pm.ResolveInfo r : getPackageManager().queryIntentActivities(i, 0))
      if (!name.isEmpty() && r.loadLabel(getPackageManager()).toString().toLowerCase().contains(name.toLowerCase())) return r.activityInfo.packageName;
    return null;
  }
  void go(Intent i) { try { startActivity(i); } catch (Exception e) { show("Yeh kaam nahi ho paya: app ya permission nahi mili."); } }
  void confirm(String q, Runnable r) { new AlertDialog.Builder(this).setMessage(q).setPositiveButton("Haan", (d, i) -> r.run()).setNegativeButton("Nahi", null).show(); }
  void act(String a, String t, String x) {
    AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
    switch (a) {
      case "youtube": go(new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage("com.google.android.youtube").putExtra(SearchManager.QUERY, t)); break;
      case "stop": am.dispatchMediaKeyEvent(new KeyEvent(0, 127)); am.dispatchMediaKeyEvent(new KeyEvent(1, 127)); break;
      case "open": { String p = pack(t); if (p != null) go(getPackageManager().getLaunchIntentForPackage(p)); else show(t + " app nahi mila."); break; }
      case "call": case "sms": case "whatsapp": {
        String n = number(t); if (n == null) { show("Contact nahi mila: " + t); break; }
        confirm(a + " → " + t + " (" + n + ")\n" + x, () -> {
          if (a.equals("call")) go(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(n))));
          else if (a.equals("sms")) go(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + n)).putExtra("sms_body", x));
          else {
            String d = n.replaceAll("[^0-9]", ""); if (d.length() == 10) d = "91" + d;
            ClickService.armedUntil = System.currentTimeMillis() + 10000;
            go(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + d + "?text=" + Uri.encode(x))).setPackage("com.whatsapp"));
          }
        }); break;
      }
      case "share_text": go(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, x).setPackage(pack(t))); break;
      case "share_file": shareApp = pack(t); startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 2); break;
      case "email": go(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + t + "?body=" + Uri.encode(x)))); break;
      case "alarm": {
        String[] h = t.split(":"); if (h.length != 2) break;
        try { go(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, Integer.parseInt(h[0])).putExtra(AlarmClock.EXTRA_MINUTES, Integer.parseInt(h[1]))); }
        catch (NumberFormatException e) { show("Time samajh nahi aaya."); } break;
      }
      case "torch_on": case "torch_off":
        try { CameraManager c = (CameraManager) getSystemService(CAMERA_SERVICE); c.setTorchMode(c.getCameraIdList()[0], a.equals("torch_on")); }
        catch (Exception e) { show("Torch nahi chali."); } break;
      case "volume_up": am.adjustStreamVolume(3, 1, 1); break;
      case "volume_down": am.adjustStreamVolume(3, -1, 1); break;
      case "home": case "back": case "notifications":
        if (ClickService.me == null) { permissions(); break; }
        ClickService.me.performGlobalAction(a.equals("home") ? 2 : a.equals("back") ? 1 : 4); break;
      case "settings": go(new Intent(Settings.ACTION_SETTINGS)); break;
    }
  }
  @Override protected void onActivityResult(int req, int res, Intent d) {
    if (req != 2 || res != RESULT_OK || d == null) return;
    Uri u = d.getData(); String type = getContentResolver().getType(u);
    Intent s = new Intent(Intent.ACTION_SEND).setType(type == null ? "*/*" : type).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    s.setClipData(ClipData.newRawUri("file", u)); go(shareApp == null ? Intent.createChooser(s, "Bhejo") : s.setPackage(shareApp));
  }
  @Override protected void onDestroy() { hush(); tts.shutdown(); if (ears != null) ears.destroy(); super.onDestroy(); }
}
