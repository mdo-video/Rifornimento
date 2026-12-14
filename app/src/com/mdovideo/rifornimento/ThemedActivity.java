package com.mdovideo.rifornimento;
import androidx.activity.ComponentActivity;
import android.os.Bundle;
/** Apply native widget and dialog theme before layout inflation; refresh resumed screens after a theme change. */
public abstract class ThemedActivity extends ComponentActivity {
    private boolean appliedLight;
    private int appliedAccent;
    Ui.Page layoutPage;
    @Override public void onConfigurationChanged(android.content.res.Configuration configuration){
        super.onConfigurationChanged(configuration);
        if(layoutPage!=null)layoutPage.reflow();
    }
    @Override protected void onCreate(Bundle state){
        appliedLight=Appearance.isLight(this);
        appliedAccent=Appearance.accent(this);
        setTheme(appliedAccent==1?(appliedLight?R.style.AppThemeLightBlue:R.style.AppThemeBlue):appliedAccent==2?(appliedLight?R.style.AppThemeLightLavender:R.style.AppThemeLavender):(appliedLight?R.style.AppThemeLight:R.style.AppTheme));
        super.onCreate(state);Ui.init(this);
    }
    @Override protected void onStart(){super.onStart();ObdAutoService.shown();}
    @Override protected void onStop(){ObdAutoService.hidden();super.onStop();}
    @Override protected void onResume(){
        super.onResume();
        if(appliedLight!=Appearance.isLight(this)||appliedAccent!=Appearance.accent(this)){recreate();return;}
        Ui.init(this);
        ObdAutoService.sync(this);
    }
}
