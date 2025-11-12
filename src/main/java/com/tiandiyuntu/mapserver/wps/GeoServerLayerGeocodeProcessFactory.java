package com.tiandiyuntu.mapserver.wps;

import org.geotools.process.factory.DescribeParameter;
import org.geotools.process.factory.DescribeProcess;
import org.geotools.process.factory.DescribeResult;
import org.geotools.process.factory.StaticMethodsProcessFactory;
import org.geotools.text.Text;
import org.geotools.util.SimpleInternationalString;
import org.opengis.feature.type.Name;
import org.opengis.util.InternationalString;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * GeoServer图层地理编码工厂类，用于在 GeoServer 中注册我们的 WPS 进程
 */
public class GeoServerLayerGeocodeProcessFactory extends StaticMethodsProcessFactory<GeoServerLayerGeocodeProcess> {

    public GeoServerLayerGeocodeProcessFactory() {
        super(Text.text("GeoServer Layer Geocoding Tools"), "gs-layer-geocode", GeoServerLayerGeocodeProcess.class);
    }
    
    /**
     * 提供工厂的标题
     */
    @Override
    public InternationalString getTitle(Name name) {
        return Text.text("GeoServer Layer Geocoding Tools");
    }
    
    /**
     * 提供工厂的描述
     */
    @Override
    public InternationalString getDescription(Name name) {
        return Text.text("提供基于GeoServer发布图层的地理编码和逆地理编码功能");
    }
    
    /**
     * 提供工厂的版本信息
     */
    @Override
    public String getVersion(Name name) {
        return "1.0.0";
    }
    
    /**
     * 提供关键字集合
     */
    public Set<String> getKeywords(Name name) {
        HashSet<String> keywords = new HashSet<>();
        keywords.add("geocode");
        keywords.add("geoserver");
        keywords.add("layer");
        keywords.add("poi");
        return Collections.unmodifiableSet(keywords);
    }
} 