package com.example.labyrinth;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.MotionEvent;
import android.graphics.*;
import android.media.*;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Vibrator;
import android.os.Build;
import java.util.*;

public class MainActivity extends Activity {
    GameView game;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        game = new GameView(this);
        setContentView(game);
    }
    @Override protected void onPause() { super.onPause(); if (game != null) game.pauseAudio(); }
    @Override protected void onResume() { super.onResume(); if (game != null) game.resumeAudio(); }

    class GameView extends View {
        Paint p = new Paint(3);
        Canvas canvas;
        int screen = 0; // 0 menu, 1 difficulty, 2 levels, 3 game, 4 win
        int difficulty = 1, level = 1, moves = 0, catX = 0, catY = 0;
        int cols = 9, rows = 11, cell = 0, ox = 0, oy = 0;
        boolean[][] walls = new boolean[11][9];
        boolean sound = true, music = true;
        float volume = 0.55f;
        MediaPlayer player;
        SharedPreferences prefs;
        float downX, downY;
        Random random = new Random();
        int[] floor = {Color.rgb(190,139,89), Color.rgb(174,120,72), Color.rgb(207,158,105)};
        int carpet = Color.rgb(55,112,117);
        int cream = Color.rgb(255,239,205);
        int dark = Color.rgb(38,54,78);
        int orange = Color.rgb(255,157,77);

        GameView(Context ctx) {
            super(ctx);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            prefs = getSharedPreferences("catmaze", MODE_PRIVATE);
            setFocusable(true);
            // No third-party music: built-in synthesized short game tones keep the project self-contained.
        }
        void pauseAudio() { }
        void resumeAudio() { }
        void tone(int f, int ms) {
            if (!sound) return;
            try {
                final int sr = 22050;
                final int n = sr * ms / 1000;
                byte[] b = new byte[n * 2];
                for (int i=0;i<n;i++) {
                    double a = Math.sin(2*Math.PI*f*i/sr) * 0.22 * volume;
                    short s = (short)(a * 32767);
                    b[2*i]=(byte)(s&255); b[2*i+1]=(byte)((s>>8)&255);
                }
                AudioTrack t = new AudioTrack(AudioManager.STREAM_MUSIC, sr,
                    AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    b.length, AudioTrack.MODE_STATIC);
                t.write(b,0,b.length); t.play();
                postDelayed(() -> { try { t.stop(); t.release(); } catch(Exception e){} }, ms+100);
            } catch(Exception e) {}
        }
        int unlocked() { return Math.max(1, Math.min(10, prefs.getInt("d"+difficulty, 1))); }
        void saveWin() {
            prefs.edit().putInt("d"+difficulty, Math.max(unlocked(), Math.min(10, level+1))).apply();
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c); canvas=c;
            int w=getWidth(), h=getHeight();
            drawWood(w,h);
            if (screen==0) drawMenu(w,h);
            else if (screen==1) drawDifficulty(w,h);
            else if (screen==2) drawLevels(w,h);
            else if (screen==3) drawGame(w,h);
            else if (screen==4) drawWin(w,h);
        }
        void fill(int color) { p.setColor(color); p.setStyle(Paint.Style.FILL); }
        void round(float l,float t,float r,float b,float rad,int color) {
            fill(color); canvas.drawRoundRect(l,t,r,b,rad,rad,p);
        }
        void text(String s,float x,float y,float size,int color, boolean bold) {
            fill(color); p.setTextSize(size); p.setTypeface(bold?Typeface.create("sans-serif-rounded",Typeface.BOLD):Typeface.create("sans-serif",Typeface.NORMAL));
            p.setTextAlign(Paint.Align.CENTER); canvas.drawText(s,x,y,p);
        }
        void drawWood(int w,int h) {
            fill(Color.rgb(190,139,89)); canvas.drawRect(0,0,w,h,p);
            for(int y=0;y<h;y+=74) {
                fill(y%148==0?Color.rgb(177,124,77):Color.rgb(202,151,98));
                canvas.drawRect(0,y,w,y+70,p);
                fill(Color.argb(55,70,42,24)); canvas.drawRect(0,y+69,w,y+73,p);
                for(int x=(y%148==0?0: w/2);x<w;x+=w/2) canvas.drawLine(x,y,x,y+70,p);
            }
            // subtle wood grain
            fill(Color.argb(25,255,235,190));
            for(int i=0;i<18;i++) canvas.drawLine((i*97)%Math.max(1,w), (i*131)%Math.max(1,h), (i*97)%Math.max(1,w)+45, (i*131)%Math.max(1,h),p);
        }
        void header(String title) {
            int w=getWidth();
            round(18,28,w-18,104,26,dark);
            text(title,w/2f,77,29,cream,true);
        }
        void button(String label,float x,float y,float bw,float bh,boolean enabled) {
            round(x-bw/2+3,y-bh/2+5,x+bw/2+3,y+bh/2+5,22,Color.argb(70,0,0,0));
            round(x-bw/2,y-bh/2,x+bw/2,y+bh/2,22,enabled?orange:Color.rgb(125,130,130));
            text(label,x,y+9,21,dark,true);
        }
        void drawMenu(int w,int h) {
            // cozy rug
            round(w*.09f,h*.19f,w*.91f,h*.66f,42,Color.rgb(139,73,71));
            round(w*.12f,h*.22f,w*.88f,h*.63f,34,Color.rgb(222,177,121));
            round(w*.16f,h*.26f,w*.84f,h*.59f,28,carpet);
            for(int i=0;i<6;i++) {
                fill(Color.argb(55,255,255,255));
                canvas.drawRoundRect(w*.18f+i*8,h*.29f,w*.82f-i*8,h*.30f,4,4,p);
            }
            drawCat(w/2f,h*.43f,Math.min(w,h)*.15f);
            text("КОТОЛАБИРИНТ",w/2f,h*.14f,30,Color.WHITE,true);
            text("Проведи котика к клубочку!",w/2f,h*.72f,17,dark,true);
            button("НАЧАТЬ ИГРАТЬ",w/2f,h*.81f,w*.68f,58,true);
            text("⚙",w*.88f,h*.91f,28,cream,true);
            text("Звук  "+(sound?"ВКЛ":"ВЫКЛ")+"     Музыка  "+(music?"ВКЛ":"ВЫКЛ"),w/2f,h*.93f,14,dark,true);
            text("−",w*.15f,h*.93f,25,dark,true); text("+",w*.85f,h*.93f,25,dark,true);
        }
        void drawCat(float x,float y,float r) {
            // tail
            p.setColor(Color.rgb(238,145,73)); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(r*.18f);
            canvas.drawArc(x-r*.68f,y-r*.05f,x+r*.85f,y+r*.88f,200,170,false,p); p.setStyle(Paint.Style.FILL);
            // ears and body
            Path ears=new Path(); ears.moveTo(x-r*.68f,y-r*.38f); ears.lineTo(x-r*.56f,y-r*1.05f); ears.lineTo(x-r*.10f,y-r*.65f);
            ears.lineTo(x+r*.48f,y-r*1.02f); ears.lineTo(x+r*.68f,y-r*.30f); ears.close();
            fill(Color.rgb(238,145,73)); canvas.drawPath(ears,p);
            fill(Color.rgb(255,192,132)); canvas.drawCircle(x,y,r*.75f,p);
            fill(Color.WHITE); canvas.drawCircle(x-r*.25f,y-r*.06f,r*.13f,p); canvas.drawCircle(x+r*.25f,y-r*.06f,r*.13f,p);
            fill(dark); canvas.drawCircle(x-r*.23f,y-r*.05f,r*.06f,p); canvas.drawCircle(x+r*.23f,y-r*.05f,r*.06f,p);
            fill(Color.rgb(220,105,112)); canvas.drawCircle(x,y+r*.15f,r*.07f,p);
            p.setColor(dark); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); canvas.drawLine(x-r*.1f,y+r*.2f,x-r*.28f,y+r*.31f,p); canvas.drawLine(x+r*.1f,y+r*.2f,x+r*.28f,y+r*.31f,p); p.setStyle(Paint.Style.FILL);
            fill(cream); canvas.drawCircle(x-r*.38f,y+r*.27f,r*.07f,p); canvas.drawCircle(x+r*.38f,y+r*.27f,r*.07f,p);
        }
        void drawDifficulty(int w,int h) {
            header("ВЫБЕРИ СЛОЖНОСТЬ");
            String[] names={"Лапочка","Проказник","Ниндзя-кот"};
            String[] desc={"Широкие проходы","Больше поворотов","Запутанные дорожки"};
            for(int i=0;i<3;i++) {
                float y=h*.32f+i*h*.17f;
                round(w*.12f,y-42,w*.88f,y+42,22, i+1==difficulty?Color.rgb(255,218,156):cream);
                text(names[i],w/2f,y-5,23,dark,true);
                text(desc[i],w/2f,y+21,14,dark,false);
            }
            button("ДАЛЬШЕ",w/2f,h*.88f,w*.55f,56,true);
            text("← НАЗАД",w*.22f,h*.95f,15,cream,true);
        }
        void drawLevels(int w,int h) {
            header("ВЫБЕРИ УРОВЕНЬ");
            text("Сложность: "+new String[]{"Лапочка","Проказник","Ниндзя-кот"}[difficulty-1],w/2f,132,17,cream,true);
            int u=unlocked();
            for(int i=1;i<=10;i++) {
                int col=(i-1)%2, row=(i-1)/2;
                float x=w*(col==0?.30f:.70f), y=h*.25f+row*h*.125f;
                boolean open=i<=u;
                round(x-54,y-36,x+54,y+36,18,open?Color.rgb(255,219,159):Color.rgb(125,120,112));
                text(open?("УРОВЕНЬ "+i):"🔒 "+i,x,y+7,17,open?dark:cream,true);
            }
            text("Открыто: "+u+"/10",w/2f,h*.91f,17,cream,true);
            text("← НАЗАД",w*.22f,h*.96f,15,cream,true);
        }
        void generateMaze() {
            rows=11; cols=9;
            for(int y=0;y<rows;y++) for(int x=0;x<cols;x++) walls[y][x]=true;
            boolean[][] seen=new boolean[rows][cols];
            ArrayList<int[]> stack=new ArrayList<>();
            stack.add(new int[]{0,0}); seen[0][0]=true; walls[0][0]=false;
            while(!stack.isEmpty()) {
                int[] a=stack.get(stack.size()-1); ArrayList<int[]> ns=new ArrayList<>();
                int[][] ds={{0,-2},{2,0},{0,2},{-2,0}};
                Collections.shuffle(Arrays.asList(ds),random);
                for(int[] d:ds) {
                    int nx=a[0]+d[0], ny=a[1]+d[1];
                    if(nx>=0&&ny>=0&&nx<cols&&ny<rows&&!seen[ny][nx]) ns.add(new int[]{nx,ny,d[0],d[1]});
                }
                if(ns.isEmpty()) stack.remove(stack.size()-1);
                else {
                    int[] n=ns.get(0); walls[a[1]+n[3]/2][a[0]+n[2]/2]=false;
                    walls[n[1]][n[0]]=false; seen[n[1]][n[0]]=true; stack.add(new int[]{n[0],n[1]});
                }
            }
            // More branching at easy; difficulty affects extra openings and visual challenge.
            int extras = difficulty==1?18:(difficulty==2?8:2);
            for(int i=0;i<extras;i++) {
                int x=1+random.nextInt(cols-2), y=1+random.nextInt(rows-2);
                walls[y][x]=false;
            }
            walls[0][0]=false; walls[rows-1][cols-1]=false;
            catX=0; catY=0; moves=0;
        }
        void startLevel(int n) { level=n; generateMaze(); screen=3; invalidate(); }
        void drawGame(int w,int h) {
            header("УРОВЕНЬ "+level+"   •   ХОДЫ "+moves);
            float maxW=w*.86f, maxH=h*.61f;
            cell=(int)Math.min(maxW/cols,maxH/rows);
            ox=(w-cell*cols)/2; oy=(int)(h*.20f);
            // carpet with stitched border
            round(ox-18,oy-18,ox+cols*cell+18,oy+rows*cell+18,28,Color.rgb(128,65,66));
            round(ox-11,oy-11,ox+cols*cell+11,oy+rows*cell+11,22,Color.rgb(230,194,143));
            round(ox-5,oy-5,ox+cols*cell+5,oy+rows*cell+5,17,carpet);
            for(int y=0;y<rows;y++) for(int x=0;x<cols;x++) {
                float l=ox+x*cell, t=oy+y*cell;
                if(walls[y][x]) {
                    round(l+1,t+1,l+cell-1,t+cell-1,5,Color.rgb(30,75,78));
                    fill(Color.argb(55,255,255,255)); canvas.drawLine(l+5,t+5,l+cell-5,t+5,p);
                } else {
                    fill(Color.argb(28,255,255,255)); canvas.drawCircle(l+cell/2f,t+cell/2f,2,p);
                }
            }
            // goal yarn ball
            float gx=ox+(cols-1)*cell+cell/2f, gy=oy+(rows-1)*cell+cell/2f;
            fill(Color.rgb(246,102,127)); canvas.drawCircle(gx,gy,cell*.31f,p);
            p.setColor(Color.WHITE); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2);
            canvas.drawArc(gx-cell*.2f,gy-cell*.2f,gx+cell*.2f,gy+cell*.2f,15,260,false,p); p.setStyle(Paint.Style.FILL);
            drawCat(ox+catX*cell+cell/2f,oy+catY*cell+cell/2f,cell*.38f);
            text("Проведи пальцем, чтобы двигать котика",w/2f,h*.88f,15,cream,true);
            text("Клубочек ждёт в правом нижнем углу!",w/2f,h*.92f,13,cream,false);
            button("← ВЫХОД",w*.22f,h*.97f,w*.36f,42,true);
            button("ЗАНОВО",w*.75f,h*.97f,w*.36f,42,true);
        }
        void drawWin(int w,int h) {
            round(w*.08f,h*.25f,w*.92f,h*.72f,34,cream);
            drawCat(w/2f,h*.40f,Math.min(w,h)*.12f);
            text("УРА! КОТИК НАШЁЛ КЛУБОК!",w/2f,h*.55f,21,dark,true);
            text("Ходов: "+moves,w/2f,h*.61f,18,dark,false);
            button(level<10?"СЛЕДУЮЩИЙ УРОВЕНЬ":"К КАРТЕ УРОВНЕЙ",w/2f,h*.68f,w*.76f,54,true);
        }
        void move(int dx,int dy) {
            int nx=catX+dx, ny=catY+dy;
            if(nx<0||ny<0||nx>=cols||ny>=rows||walls[ny][nx]) { tone(170,55); return; }
            catX=nx; catY=ny; moves++; tone(560,45);
            if(catX==cols-1&&catY==rows-1) { saveWin(); screen=4; tone(850,160); }
            invalidate();
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            float x=e.getX(), y=e.getY(); int w=getWidth(), h=getHeight();
            if(e.getAction()==MotionEvent.ACTION_DOWN) { downX=x; downY=y; return true; }
            if(e.getAction()==MotionEvent.ACTION_UP) {
                if(screen==0) {
                    if(y>h*.76f&&y<h*.87f) { screen=1; }
                    else if(y>h*.89f) {
                        if(x<w*.3f) volume=Math.max(.1f,volume-.1f);
                        else if(x>w*.7f) volume=Math.min(1f,volume+.1f);
                        else sound=!sound;
                    }
                } else if(screen==1) {
                    if(y>h*.88f) screen=2;
                    else if(y>h*.25f&&y<h*.78f) {
                        difficulty=Math.max(1,Math.min(3,(int)((y-h*.25f)/(h*.17f))+1));
                    } else if(y>h*.92f) screen=0;
                } else if(screen==2) {
                    if(y>h*.93f) screen=1;
                    else {
                        for(int i=1;i<=10;i++) {
                            int col=(i-1)%2,row=(i-1)/2;
                            float cx=w*(col==0?.30f:.70f), cy=h*.25f+row*h*.125f;
                            if(Math.abs(x-cx)<58&&Math.abs(y-cy)<40&&i<=unlocked()) startLevel(i);
                        }
                    }
                } else if(screen==3) {
                    if(y>h*.94f) {
                        if(x<w*.48f) screen=2; else startLevel(level);
                    } else {
                        float dx=x-downX, dy=y-downY;
                        if(Math.max(Math.abs(dx),Math.abs(dy))<18) {
                            if(x<ox||x>ox+cols*cell||y<oy||y>oy+rows*cell) return true;
                            float cx=ox+catX*cell+cell/2f, cy=oy+catY*cell+cell/2f;
                            dx=x-cx; dy=y-cy;
                        }
                        if(Math.abs(dx)>Math.abs(dy)) move(dx>0?1:-1,0); else move(0,dy>0?1:-1);
                    }
                } else if(screen==4) {
                    if(level<10) startLevel(level+1); else screen=2;
                }
                invalidate(); return true;
            }
            return true;
        }
    }
}
