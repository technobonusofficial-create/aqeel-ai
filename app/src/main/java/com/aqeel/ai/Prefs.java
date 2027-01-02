package com.aqeel.ai;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.security.KeyStore;
import java.nio.charset.StandardCharsets;

public final class Prefs {
    public final SharedPreferences p;
    public Prefs(Context c){p=c.getSharedPreferences("aqeel_prefs",Context.MODE_PRIVATE);}
    public Prefs(SharedPreferences p){this.p=p;}
    public String get(String key,String d){return p.getString(key,d);}
    public String themeId(){return get("ui_theme","pearl");}
    public String orbStyle(){return get("orb_style","Aura");}
    public boolean flag(String key){return p.getBoolean(key,false);}
    public void set(String key,String value){p.edit().putString(key,value).apply();}
    public void set(String key,boolean value){p.edit().putBoolean(key,value).apply();}
    public boolean setCommit(String key,String value){return p.edit().putString(key,value).commit();}
    public boolean setCommit(String key,boolean value){return p.edit().putBoolean(key,value).commit();}
    private javax.crypto.SecretKey key() throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias("aqeel_private_v1")){
            KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
            gen.init(new KeyGenParameterSpec.Builder("aqeel_private_v1",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            gen.generateKey();
        }
        return (javax.crypto.SecretKey)ks.getKey("aqeel_private_v1",null);
    }
    public void secret(String name,String value) throws Exception{
        if(value.isEmpty()){p.edit().remove(name).apply();return;}
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
        String encoded=Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(value.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
        set(name,encoded);
    }
    public String secret(String name){try{
        String[] v=get(name,"").split(":"); if(v.length!=2)return "";
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(v[0],Base64.NO_WRAP)));
        return new String(c.doFinal(Base64.decode(v[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }catch(Exception e){return "";}}
}
