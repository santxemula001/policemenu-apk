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
import android.widget.Toast;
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
    private LinearLayout container;
    private boolean menuAberto = false;
    private TextView botaoFlutuante;
    private WindowManager.LayoutParams lpBotao;
    private int lastX, lastY, iniX, iniY;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newFixedThreadPool(2);

    // Categorias do menu policial
    private static final String[][] MENU = {
        {"🚔 VIATURAS", null},
        {"Viatura Sedã", "veh police"},
        {"Viatura Buffalo", "veh police2"},
        {"Viatura Interceptor", "veh police3"},
        {"Viatura Não Marcada", "veh police4"},
        {"Viatura Van", "veh policet"},
        {"Moto Policial", "veh policeb"},
        {"Sheriff Cruiser", "veh sheriff"},
        {"Sheriff SUV", "veh sheriff2"},
        {"Helicóptero Policial", "veh polmav"},
        {"FIB Buffalo", "veh fbi"},
        {"FIB SUV", "veh fbi2"},

        {"👮 JOGADOR", null},
        {"Curar Jogador", "heal"},
        {"Dar Armadura", "armour"},
        {"God Mode ON", "invincible 0"},
        {"God Mode OFF", "invincible 3"},
        {"Nunca Procurado ON", "neverwanted 1"},
        {"Nunca Procurado OFF", "neverwanted 0"},
        {"Limpar Procurado", "wanted 0"},

        {"⭐ NÍVEL PROCURADO", null},
        {"Procurado 1 estrela", "wanted 1"},
        {"Procurado 2 estrelas", "wanted 2"},
        {"Procurado 3 estrelas", "wanted 3"},
        {"Procurado 4 estrelas", "wanted 4"},
        {"Procurado 5 estrelas", "wanted 5"},

        {"🔫 ARMAS", null},
        {"Armas Básicas", "giveweapons small"},
        {"Armas Policiais", "giveweapons cop"},
        {"Todas as Armas", "giveweapons all"},

        {"🌤 CLIMA", null},
        {"Ensolarado", "weather sunny"},
        {"Nublado", "weather overcast"},
        {"Chuva", "weather thunder"},
        {"Neve", "weather snow"},
        {"Névoa", "weather smog"},
        {"Limpo", "weather clearing"},

        {"📍 TELEPORTE", null},
        {"Aeroporto", "tpalias airport"},
        {"Pier", "tpalias pier"},
        {"Monte Chilliad", "tpalias chilliad"},
        {"Farol", "tpalias lighthouse"},
        {"Torre", "tpalias tower"},
        {"Ilha", "tpalias island"},
        {"Cidade", "tpalias city"},
        {"Garagem", "tpalias garage"},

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
            .setContentText("Menu ativo — toque no botão flutuante")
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
                        if (dx < 10 && dy < 10) {
                            toggleMenu();
                        }
                        return true;
                }
                return false;
            }
        });

        wm.addView(botaoFlutuante, lpBotao);
    }

    private void toggleMenu() {
        if (menuAberto) {
            fecharMenu();
        } else {
            abrirMenu();
        }
    }

    private void abrirMenu() {
        menuAberto = true;

        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackgroundColor(Color.argb(230, 10, 10, 10));
        raiz.setPadding(12, 12, 12, 12);

        // título
        TextView titulo = new TextView(this);
        titulo.setText("POLICE MENU V");
        titulo.setTextColor(Color.rgb(220, 30, 30));
        titulo.setTextSize(15);
        titulo.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        titulo.setGravity(android.view.Gravity.CENTER);
        titulo.setPadding(0, 0, 0, 8);
        raiz.addView(titulo);

        // status
        status = new TextView(this);
        status.setText("pronto");
        status.setTextColor(Color.rgb(150, 150, 150));
        status.setTextSize(10);
        status.setGravity(android.view.Gravity.CENTER);
        status.setPadding(0, 0, 0, 8);
        raiz.addView(status);

        // scroll
        ScrollView scroll = new ScrollView(this);
        container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);

        // popula botões
        for (final String[] item : MENU) {
            if (item[1] == null) {
                // cabeçalho de categoria
                TextView cat = new TextView(this);
                cat.setText(item[0]);
                cat.setTextColor(Color.rgb(255, 180, 0));
                cat.setTextSize(12);
                cat.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                cat.setPadding(4, 12, 4, 4);
                container.addView(cat);
            } else {
                // botão de ação
                final String cmd = item[1];
                TextView btn = new TextView(this);
                btn.setText("  " + item[0]);
                btn.setTextColor(Color.WHITE);
                btn.setTextSize(13);
                btn.setPadding(8, 10, 8, 10);
                btn.setBackgroundColor(Color.argb(80, 255, 255, 255));

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 2, 0, 2);
                btn.setLayoutParams(lp);

                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        executarComando(cmd);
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
        if (root != null) {
            wm.removeView(root);
            root = null;
        }
    }

    private void executarComando(final String cmd) {
        setStatus("enviando: " + cmd);
        pool.execute(new Runnable() {
            @Override
            public void run() {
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
                    final String resultado = resp != null ? resp : "sem resposta";
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            setStatus(resultado);
                        }
                    });
                } catch (Exception e) {
                    final String erro = "erro: " + e.getMessage();
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            setStatus(erro);
                        }
                    });
                }
            }
        });
    }

    private void setStatus(String msg) {
        if (status != null) status.setText(msg);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        fecharMenu();
        if (botaoFlutuante != null) wm.removeView(botaoFlutuante);
        pool.shutdown();
        super.onDestroy();
    }
}
