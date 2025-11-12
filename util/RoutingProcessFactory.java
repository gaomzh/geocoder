package com.tiandiyuntu.mapserver.wps;

import org.geotools.process.factory.StaticMethodsProcessFactory;
import org.geotools.text.Text;
import org.opengis.util.InternationalString;

public class RoutingProcessFactory extends StaticMethodsProcessFactory<RoutingProcess> {

    public RoutingProcessFactory() {
        super(Text.text("导航规划"), "tdyt-routing", RoutingProcess.class);
    }

    @Override
    public InternationalString getTitle() {
        return Text.text("导航规划WPS进程");
    }
}
