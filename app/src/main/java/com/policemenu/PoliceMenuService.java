package com.policemenu;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PoliceMenuService extends Service {
    private static final int PORT = 27015;
    private static final String HOST = "127.0.0.1";

    private WindowManager wm;
    private View root;
    private TextView status;
    private boolean menuAberto = false;
    private TextView botaoFlutuante;
    private WindowManager.LayoutParams lpBotao;
    private int lastX, lastY, iniX, iniY;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newFixedThreadPool(2);

    // cmd com múltiplos passos: separados por "|"
    private static final String[][] MENU = {
        {"🚔 VIATURAS", null},
        {"Viatura Sedã",         "veh police"},
        {"Viatura Buffalo",      "veh police2"},
        {"Viatura Interceptor",  "veh police3"},
        {"Viatura Não Marcada",  "veh police4"},
        {"Viatura Van",          "veh policet"},
        {"Moto Policial",        "veh policeb"},
        {"Sheriff Cruiser",      "veh sheriff"},
        {"Sheriff SUV",          "veh sheriff2"},
        {"Helicóptero Policial", "veh polmav"},
        {"FIB Buffalo",          "veh fbi"},
        {"FIB SUV",              "veh fbi2"},
        {"Barco Polícia",        "veh predator"},
        {"Riot Van",             "veh riot"},

        {"👮 SKIN POLICIAL", null},
        {"Policial LSPD",        "skin s_m_y_cop_01|respawn"},
        {"Policial LSPD 2",      "skin s_m_y_cop_02|respawn"},
        {"Policial Highway",     "skin s_m_y_hwaycop_01|respawn"},
        {"Sheriff",              "skin s_m_y_sheriff_01|respawn"},
        {"FIB Agente",           "skin s_m_m_fiboffice_01|respawn"},
        {"FIB Agente 2",         "skin s_m_m_fiboffice_02|respawn"},
        {"SWAT",                 "skin s_m_y_swat_01|respawn"},
        {"Armored SWAT",         "skin s_m_m_armoured_01|respawn"},
        {"Policial Feminina",    "skin s_f_y_cop_01|respawn"},
        {"Restaurar Michael",    "skin player_zero|respawn"},
        {"Restaurar Franklin",   "skin player_one|respawn"},
        {"Restaurar Trevor",     "skin player_two|respawn"},

        {"🎙 REFORÇOS", null},
        {"Spawnar Policial",     "spawnped s_m_y_cop_01"},
        {"Spawnar Sheriff",      "spawnped s_m_y_sheriff_01"},
        {"Spawnar SWAT",         "spawnped s_m_y_swat_01"},
        {"Spawnar FIB",          "spawnped s_m_m_fiboffice_01"},
        {"Spawnar Viatura",      "veh police"},
        {"Spawnar Heli",         "veh polmav"},

        {"👮 JOGADOR", null},
        {"Curar Jogador",        "heal"},
        {"Dar Armadura",         "armour"},
        {"God Mode ON",          "invincible 0"},
        {"God Mode OFF",         "invincible 3"},
        {"Nunca Procurado ON",   "neverwanted 1"},
        {"Nunca Procurado OFF",  "neverwanted 0"},
        {"Limpar Procurado",     "wanted 0"},

        {"⭐ NÍVEL PROCURADO", null},
        {"1 Estrela",  "wanted 1"},
        {"2 Estrelas", "wanted 2"},
        {"3 Estrelas", "wanted 3"},
        {"4 Estrelas", "wanted 4"},
        {"5 Estrelas", "wanted 5"},

        {"🔫 ARMAS", null},
        {"Armas Básicas",   "giveweapons small"},
        {"Armas Policiais", "giveweapons cop"},
        {"Todas as Armas",  "giveweapons all"},

        {"🌤 CLIMA", null},
        {"Ensolarado", "weather sunny"},
        {"Nublado",    "weather overcast"},
        {"Chuva",      "weather thunder"},
        {"Neve",       "weather snow"},
        {"Névoa",      "weather smog"},
        {"Limpo",      "weather clearing"},

        {"📍 TELEPORTE", null},
        {"Aeroporto",      "tpalias airport"},
        {"Pier",           "tpalias pier"},
        {"Monte Chilliad", "tpalias chilliad"},
        {"Farol",          "tpalias lighthouse"},
        {"Torre",          "tpalias tower"},
        {"Ilha",           "tpalias island"},
        {"Cidade",         "tpalias city"},
        {"Garagem",        "tpalias garage"},

        {"💰 DINHEIRO", null},
        {"Dar Dinheiro", "money"},
    };

    @Override
    public void onCreate() {
        super.onCreate();
        criarNotificacao();
        criarBotaoFlutuante();
    }

    private void criarNotificacao() {
        String channelId = "policemenu";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(
                channelId, "Police Menu V", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, channelId)
            : new Notification.Builder(this);
        startForeground(201, builder
            .setContentTitle("Police Menu V")
            .setContentText("Menu ativo")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .build());
    }

    private void criarBotaoFlutuante() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        botaoFlutuante = new TextView(this);
        botaoFlutuante.setText("🚔");
        botaoFlutuante.setTextSize(28);
        botaoFlutuante.setBackgroundColor(Color.argb(220, 180, 0, 0));
        botaoFlutuante.setPadding(16, 8, 16, 8);

        int tipo = Build.VERSION.SDK_INT >= 26
            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            : WindowManager.LayoutParams.TYPE_PHONE;

        lpBotao = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            tipo,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT);
        lpBotao.gravity = Gravity.TOP | Gravity.LEFT;
        lpBotao.x = 20;
        lpBotao.y = 300;

        botaoFlutuante.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        lastX = (int) e.getRawX();
                        lastY = (int) e.getRawY();
                        iniX = lpBotao.x;
                        iniY = lpBotao.y;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        lpBotao.x = iniX + (int)(e.getRawX() - lastX);
                        lpBotao.y = iniY + (int)(e.getRawY() - lastY);
                        wm.updateViewLayout(botaoFlutuante, lpBotao);
                        return true;
                    case MotionEvent.ACTION_UP:
                        int dx = Math.abs((int)e.getRawX() - lastX);
                        int dy = Math.abs((int)e.getRawY() - lastY);
                        if (dx < 10 && dy < 10) toggleMenu();
                        return true;
                }
                return false;
            }
        });
        wm.addView(botaoFlutuante, lpBotao);
    }

    private void toggleMenu() {
        if (menuAberto) fecharMenu(); else abrirMenu();
    }

    private void abrirMenu() {
        menuAberto = true;
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackgroundColor(Color.argb(235, 8, 8, 8));
        raiz.setPadding(10, 10, 10, 10);

        // título
        TextView titulo = new TextView(this);
        titulo.setText("POLICE MENU V");
        titulo.setTextColor(Color.rgb(220, 30, 30));
        titulo.setTextSize(15);
        titulo.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        titulo.setGravity(android.view.Gravity.CENTER);
        titulo.setPadding(0, 0, 0, 4);
        raiz.addView(titulo);

        // status
        status = new TextView(this);
        status.setText("pronto");
        status.setTextColor(Color.rgb(120, 200, 120));
        status.setTextSize(10);
        status.setGravity(android.view.Gravity.CENTER);
        status.setPadding(0, 0, 0, 6);
        raiz.addView(status);

        // scroll
        ScrollView scroll = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);

        for (final String[] item : MENU) {
            if (item[1] == null) {
                TextView cat = new TextView(this);
                cat.setText(item[0]);
                cat.setTextColor(Color.rgb(255, 180, 0));
                cat.setTextSize(11);
                cat.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                cat.setPadding(4, 10, 4, 3);
                container.addView(cat);
            } else {
                final String cmd = item[1];
                TextView btn = new TextView(this);
                btn.setText("  " + item[0]);
                btn.setTextColor(Color.WHITE);
                btn.setTextSize(13);
                btn.setPadding(8, 10, 8, 10);
                btn.setBackgroundColor(Color.argb(70, 255, 255, 255));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 2, 0, 2);
                btn.setLayoutParams(lp);
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        executarComandos(cmd);
                    }
                });
                container.addView(btn);
            }
        }

        scroll.addView(container);
        raiz.addView(scroll);

        int tipo = Build.VERSION.SDK_INT >= 26
            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
            680, 900, tipo,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.x = 60;
        lp.y = 80;
        root = raiz;
        wm.addView(root, lp);
    }

    private void fecharMenu() {
        menuAberto = false;
        if (root != null) { wm.removeView(root); root = null; }
    }

    // Suporta múltiplos comandos separados por "|"
    private void executarComandos(final String cmds) {
        final String[] lista = cmds.split("\\|");
        setStatus("enviando...");
        pool.execute(new Runnable() {
            @Override
            public void run() {
                String ultimoResp = "";
                for (String cmd : lista) {
                    ultimoResp = enviar(cmd.trim());
                    if (ultimoResp.startsWith("err")) break;
                    try { Thread.sleep(600); } catch (Exception ignored) {}
                }
                final String resp = ultimoResp;
                main.post(new Runnable() {
                    @Override public void run() { setStatus(resp); }
                });
            }
        });
    }

    private String enviar(String cmd) {
        try {
            Socket socket = new Socket();
            socket.connect(new InetSocketAddress(HOST, PORT), 600);
            socket.setSoTimeout(3000);
            OutputStream out = socket.getOutputStream();
            out.write((cmd + "\n").getBytes("UTF-8"));
            out.flush();
            String resp = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), "UTF-8")).readLine();
            socket.close();
            return resp != null ? resp : "ok";
        } catch (Exception e) {
            return "erro: " + e.getMessage();
        }
    }

    private void setStatus(String msg) {
        if (status != null) status.setText(msg);
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        fecharMenu();
        if (botaoFlutuante != null) wm.removeView(botaoFlutuante);
        pool.shutdown();
        super.onDestroy();
    }
}
