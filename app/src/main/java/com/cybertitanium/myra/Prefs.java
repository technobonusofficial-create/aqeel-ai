package com.cybertitanium.myra;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.security.KeyStore;
import java.nio.charset.StandardCharsets;

final class Prefs {
    final SharedPreferences p;
    Prefs(Context c){p=c.getSharedPreferences("myra",Context.MODE_PRIVATE);}
    Prefs(SharedPreferences p){this.p=p;}
    String get(String key,String d){return p.getString(key,d);}
    String themeId(){return get("ui_theme","pearl");}
    String orbStyle(){return get("orb_style","Aura");}
    boolean flag(String key){return p.getBoolean(key,false);}
    void set(String key,String value){p.edit().putString(key,value).apply();}
    void set(String key,boolean value){p.edit().putBoolean(key,value).apply();}
    boolean setCommit(String key,String value){return p.edit().putString(key,value).commit();}
    boolean setCommit(String key,boolean value){return p.edit().putBoolean(key,value).commit();}
    private javax.crypto.SecretKey key() throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(!ks.containsAlias("myra_private_v1")){
            KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
            gen.init(new KeyGenParameterSpec.Builder("myra_private_v1",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            gen.generateKey();
        }
        return (javax.crypto.SecretKey)ks.getKey("myra_private_v1",null);
    }
    void secret(String name,String value) throws Exception{
        if(value.isEmpty()){p.edit().remove(name).apply();return;}
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
        String encoded=Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(value.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
        set(name,encoded);
    }
    String secret(String name){try{
        String[] v=get(name,"").split(":"); if(v.length!=2)return "";
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(v[0],Base64.NO_WRAP)));
        return new String(c.doFinal(Base64.decode(v[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }catch(Exception e){return "";}}
}
