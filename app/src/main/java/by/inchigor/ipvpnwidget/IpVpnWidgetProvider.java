package by.inchigor.ipvpnwidget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;

public class IpVpnWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_REFRESH = "by.inchigor.ipvpnwidget.action.REFRESH";

    @Override
    public void onEnabled(Context context) {
        super.onEnabled(context);
        IpRepository.registerNetworkCallback(context);
    }

    @Override
    public void onDisabled(Context context) {
        IpRepository.unregisterNetworkCallback(context);
        super.onDisabled(context);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        IpRepository.registerNetworkCallback(context);
        IpRepository.refreshAsync(context, false, null);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        IpRepository.registerNetworkCallback(context);
        if (ACTION_REFRESH.equals(intent.getAction())) {
            PendingResult pendingResult = goAsync();
            IpRepository.refreshAsync(context, true, info -> pendingResult.finish());
        } else {
            super.onReceive(context, intent);
        }
    }
}
