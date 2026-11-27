package com.bytefix.ultra;
public class ByteFixNotifications extends android.service.notification.NotificationListenerService {
    static volatile java.util.List<android.graphics.drawable.Icon> icons=java.util.Collections.emptyList();
    static volatile java.util.List<android.service.notification.StatusBarNotification> entries=java.util.Collections.emptyList();
    static volatile ByteFixNotifications active;
    static int count(String pkg){int c=0;for(android.service.notification.StatusBarNotification n:entries)if(pkg.equals(n.getPackageName()))c++;return c;}
    private void refresh(){
        java.util.List<android.service.notification.StatusBarNotification> cards=new java.util.ArrayList<>();
        java.util.List<android.graphics.drawable.Icon> next=new java.util.ArrayList<>();
        try{for(android.service.notification.StatusBarNotification n:getActiveNotifications()){
            android.app.Notification notification=n.getNotification();
            if(notification.visibility==android.app.Notification.VISIBILITY_SECRET || (notification.flags & android.app.Notification.FLAG_GROUP_SUMMARY)!=0)continue;
            cards.add(n); android.graphics.drawable.Icon icon=notification.getSmallIcon();if(icon!=null)next.add(icon);
        }}catch(Exception ignored){} icons=next; entries=cards;
    }
    @Override public void onListenerConnected(){active=this;refresh();}
    @Override public void onNotificationPosted(android.service.notification.StatusBarNotification n){refresh();}
    @Override public void onNotificationRemoved(android.service.notification.StatusBarNotification n){refresh();}
    @Override public void onListenerDisconnected(){active=null;entries=java.util.Collections.emptyList();icons=java.util.Collections.emptyList();}
}
