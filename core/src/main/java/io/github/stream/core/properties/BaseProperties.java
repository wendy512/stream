package io.github.stream.core.properties;

import java.util.Map;

import cn.hutool.core.map.MapUtil;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 配置抽象
 * @author wendy512@yeah.net
 * @date 2023-05-23 14:14:04
 * @since 1.0.0
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class BaseProperties {
    private Map original;

    public Object get(String key) {
        return original.get(key);
    }

    public String getString(String key) {
        return MapUtil.getStr(original, key);
    }

    public String getString(String key, String defaultValue) {
        return MapUtil.getStr(original, key, defaultValue);
    }

    public boolean getBooleanValue(String key) {
        return MapUtil.getBool(original, key, false);
    }

    public boolean getBooleanValue(String key, boolean defaultValue) {
        return MapUtil.getBool(original, key, defaultValue);
    }

    public int getInt(String key) {
        return MapUtil.getInt(original, key, 0);
    }

    public int getInt(String key, int defaultValue) {
        return MapUtil.getInt(original, key, defaultValue);
    }

    public Integer getInteger(String key) {
        return MapUtil.getInt(original, key);
    }

    public BaseProperties getProperties(String key) {
        Map childConfig = MapUtil.get(this.original, key, Map.class);
        if (null == childConfig) {
            return null;
        }
        BaseProperties properties = new BaseProperties();
        properties.setOriginal(childConfig);
        return properties;
    }
}
