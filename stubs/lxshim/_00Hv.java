package lxshim;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.os.Bundle;
import java.util.ArrayList;

public final class _00Hv {
    public Notification A0A;
    public PendingIntent A0C;
    public Context A0E;
    public Bundle A0F;
    public _00Hp A0K;
    public CharSequence A0N;
    public CharSequence A0O;
    public CharSequence A0P;
    public CharSequence A0Q;
    public String A0V;
    public ArrayList<Object> A0Z;

    public native Notification A04();
    public native void A08(PendingIntent pi, CharSequence title, int icon);
    public native void A0D(_00Hp style);
    public native void A0F(CharSequence text);
    public native void A0G(CharSequence title);
    public native void A0H(CharSequence ticker);
}
