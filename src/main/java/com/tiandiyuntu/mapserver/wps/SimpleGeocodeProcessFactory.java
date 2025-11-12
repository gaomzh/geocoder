package com.tiandiyuntu.mapserver.wps;

import org.geotools.process.factory.StaticMethodsProcessFactory;
import org.geotools.text.Text;
import org.opengis.feature.type.Name;
import org.opengis.util.InternationalString;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 简化的地理编码WPS进程工厂类
 */
public class SimpleGeocodeProcessFactory extends StaticMethodsProcessFactory<SimpleGeocodeProcess> {

    public SimpleGeocodeProcessFactory() {
        super(Text.text("Tiandiyuntu Geocoding Tools"), "tdyt-geocode", SimpleGeocodeProcess.class);
    }

    @Override
    public InternationalString getTitle(Name name) {
        return Text.text("Tiandiyuntu Geocoding Tools");
    }

    @Override
    public InternationalString getDescription(Name name) {
        return Text.text("地理编码工具");
    }

    @Override
    public String getVersion(Name name) {
        return "1.0.0";
    }

    public Set<String> getKeywords(Name name) {
        HashSet<String> keywords = new HashSet<>();
        keywords.add("geocode");
        keywords.add("simple");
        keywords.add("geoserver");
        return Collections.unmodifiableSet(keywords);
    }
}