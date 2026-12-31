package com.cybertitanium.myra;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

/** Official contact channels for AQEEL AI owner and developer Akil Akhtar. */
final class SocialLinks {
    static final class Item {
        final String label, handle, url;
        final int iconRes;
        Item(String label, String handle, String url, int iconRes) {
            this.label = label;
            this.handle = handle;
            this.url = url;
            this.iconRes = iconRes;
        }
    }

    static final Item[] ALL = {
            new Item("YouTube", "@Techno_Bonus", "https://www.youtube.com/@Techno_Bonus", R.drawable.ic_brand_youtube),
            new Item("Facebook", "akilbhaiofficial", "https://www.facebook.com/akilbhaiofficial", R.drawable.ic_brand_facebook),
            new Item("Instagram", "akilbhaiofficial", "https://www.instagram.com/akilbhaiofficial/", R.drawable.ic_brand_instagram),
            new Item("WhatsApp", "+91 75610 12501", "https://wa.me/917561012501", R.drawable.ic_brand_whatsapp)
    };

    static void open(Context c, Item item) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(item.url));
            if (!(c instanceof android.app.Activity)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(c, "No app or browser available to open " + item.label, Toast.LENGTH_LONG).show();
        }
    }
}
