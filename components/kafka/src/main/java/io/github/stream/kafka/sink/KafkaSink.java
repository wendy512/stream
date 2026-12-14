/**
 * Copyright wendy512@yeah.net
 * <p>
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 * <p>
 * http://www.apache.org/licenses/LICENSE-2.0
 * <p>
 * Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
 * an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations under the License.
 */

package io.github.stream.kafka.sink;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;

import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import io.github.stream.core.Message;
import io.github.stream.core.configuration.ConfigContext;
import io.github.stream.core.sink.AbstractSink;
import lombok.extern.slf4j.Slf4j;

/**
 * kafka 输出
 * @author wendy512@yeah.net
 * @date 2023-05-23 17:01:52
 * @since 1.0.0
 */
@Slf4j
public class KafkaSink extends AbstractSink<Object> {

    private KafkaProducer kafkaProducer;

    @Override
    public void configure(ConfigContext context) {
        Map config = context.getInstance().getOriginal();
        if (null == config) {
            throw new IllegalArgumentException("Kafka sink config cannot empty");
        }
        config.putIfAbsent(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        config.putIfAbsent(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        this.kafkaProducer = new KafkaProducer(config);
    }

    @Override
    public void stop() {
        kafkaProducer.close();
        super.stop();
    }

    @Override
    @SuppressWarnings("unchecked")
    public void process(List<Message<Object>> messages) {
        for (Message<Object> message : messages) {
            Map<String, Object> headers = message.getHeaders();

            // record的topic、key、partition、timestamp从header中提取
            String topic = MapUtil.getStr(headers, "topic");
            Object key = headers.get("key");
            Integer partition = MapUtil.getInt(headers, "partition");
            Long timestamp = MapUtil.getLong(headers, "timestamp");
            // 自定义kafka header统一存放在header key下
            Map<String, Object> kafkaHeaders = (Map<String, Object>) headers.get("header");

            Object payload = message.getPayload();
            if (StrUtil.isBlank(topic)) {
                log.warn("kafka sink message topic is empty, skip send message: {}", payload);
                continue;
            }

            send(topic, partition, timestamp, key, payload, kafkaHeaders);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public void send(String topic, Integer partition, Long timestamp, Object key, Object payload,
                     Map<String, Object> kafkaHeaders) {

        ProducerRecord record;
        if (timestamp != null) {
            // timestamp不为空，使用带时间戳的构造方法，key、partition允许为空
            record = new ProducerRecord(topic, partition, timestamp, key, payload);
        } else if (key == null && partition == null) {
            // key、partition均为空，只指定topic和消息体
            record = new ProducerRecord(topic, payload);
        } else if (key == null) {
            // key为空、partition不为空，发送到指定分区
            record = new ProducerRecord(topic, partition, null, payload);
        } else if (partition == null) {
            // partition为空、key不为空，由key决定分区
            record = new ProducerRecord(topic, key, payload);
        } else {
            // key、partition均不为空，指定分区并携带key
            record = new ProducerRecord(topic, partition, key, payload);
        }

        // header中的自定义头写入record，byte[]直接使用，其他类型转为UTF-8字节
        if (kafkaHeaders != null) {
            kafkaHeaders.forEach((name, value) -> {
                if (value != null) {
                    byte[] bytes = value instanceof byte[] ? (byte[]) value
                            : ObjectUtil.toString(value).getBytes(StandardCharsets.UTF_8);
                    record.headers().add(name, bytes);
                }
            });
        }

        kafkaProducer.send(record);
    }
}
