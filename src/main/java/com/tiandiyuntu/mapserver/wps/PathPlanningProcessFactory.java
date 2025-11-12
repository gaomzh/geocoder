package com.tiandiyuntu.mapserver.wps;

import org.geotools.process.factory.AnnotatedBeanProcessFactory;
import org.geotools.process.factory.StaticMethodsProcessFactory;
import org.geotools.text.Text;
import org.opengis.util.InternationalString;

/**
 * 路径规划WPS进程工厂
 */
public class PathPlanningProcessFactory extends StaticMethodsProcessFactory<PathPlanningProcess> {

    public PathPlanningProcessFactory() {
        super(Text.text("路径规划"), "tdyt-pathplanning", PathPlanningProcess.class);
    }

    @Override
    public InternationalString getTitle() {
        return Text.text("路径规划WPS进程");
    }
} 