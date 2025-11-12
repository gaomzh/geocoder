package com.tiandiyuntu.mapserver.wrapper;

import org.opengis.feature.simple.SimpleFeature;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AttributeIndexWrapper {
    private final String attributeName;
    private final Map<String, List<SimpleFeature>> exactIndex = new HashMap<>();
    private final Map<String, List<SimpleFeature>> fuzzyIndex = new HashMap<>();
    private final Map<String, List<SimpleFeature>> pinyinIndex = new HashMap<>();

    public AttributeIndexWrapper(String attributeName) {
        this.attributeName = attributeName;
    }

    public void addFeature(SimpleFeature feature) {
        Object value = feature.getAttribute(attributeName);
        if (value != null) {
            String strValue = value.toString().toLowerCase();

            // 精确索引
            exactIndex.computeIfAbsent(strValue, k -> new ArrayList<>()).add(feature);

            // 模糊索引（按词分割）
            String[] words = strValue.split("\\s+");
            for (String word : words) {
                if (word.length() > 1) {
                    fuzzyIndex.computeIfAbsent(word, k -> new ArrayList<>()).add(feature);
                }
            }

            // 拼音索引（简化实现）
            String pinyin = convertToPinyin(strValue);
            pinyinIndex.computeIfAbsent(pinyin, k -> new ArrayList<>()).add(feature);
        }
    }

    public void buildIndex() {
        // 索引已构建完成
    }

    public List<SimpleFeature> exactSearch(String keyword) {
        return exactIndex.getOrDefault(keyword.toLowerCase(), new ArrayList<>());
    }

    public List<SimpleFeature> fuzzySearch(String keyword, int maxResults) {
        List<SimpleFeature> results = new ArrayList<>();
        String lowerKeyword = keyword.toLowerCase();

        // 按相关性排序
        Map<SimpleFeature, Integer> scores = new HashMap<>();

        for (Map.Entry<String, List<SimpleFeature>> entry : fuzzyIndex.entrySet()) {
            String word = entry.getKey();
            if (word.contains(lowerKeyword) || lowerKeyword.contains(word)) {
                int score = calculateSimilarity(word, lowerKeyword);
                for (SimpleFeature feature : entry.getValue()) {
                    scores.merge(feature, score, Integer::max);
                }
            }
        }

        // 按分数排序并返回结果
        return scores.entrySet().stream()
                .sorted(Map.Entry.<SimpleFeature, Integer>comparingByValue().reversed())
                .limit(maxResults)
                .map(Map.Entry::getKey)
                .collect(ArrayList::new, ArrayList::add, ArrayList::addAll);
    }

    public List<SimpleFeature> pinyinSearch(String pinyinKeyword, int maxResults) {
        return pinyinIndex.getOrDefault(pinyinKeyword.toLowerCase(), new ArrayList<>());
    }

    private int calculateSimilarity(String word1, String word2) {
        // 简单的相似度计算
        if (word1.equals(word2)) return 100;
        if (word1.contains(word2) || word2.contains(word1)) return 80;
        if (word1.startsWith(word2) || word2.startsWith(word1)) return 60;
        return 0;
    }

    private String convertToPinyin(String text) {
        // 简化实现，实际应用中应使用真正的拼音转换
        return text.toLowerCase();
    }
}
