package com.example.mymusicapp;

import android.app.Application;

import com.example.mymusicapp.player.MusicPlayerManager;

public class MusicApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        MusicPlayerManager.getInstance().init(this);
    }
}
