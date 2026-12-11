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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;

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
    public void process(List<Message<Object>> messages) {
        for (Message<Object> message : messages) {
            // MessageHeaders不可变，复制后通过remove提取topic、key、partition，剩余作为自定义header
            Map<String, Object> headers = new HashMap<>(message.getHeaders());
            String topic = Objects.toString(headers.remove("topic"), null);
            Object key = headers.remove("key");
            Integer partition = MapUtils.getInteger(headers, "partition");
            headers.remove("partition");
            Object payload = message.getPayload();
            if (StringUtils.isBlank(topic)) {
                continue;
            }

            send(topic, partition, key, payload, headers);
        }
    }

    public void send(String topic, Integer partition, Object key, Object payload, Map<String, Object> headers) {
        ProducerRecord record;
        if (key == null && partition == null) {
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

        // 剩余header作为自定义header写入，byte[]直接使用，其他类型转为UTF-8字节
        headers.forEach((name, value) -> {
            if (value != null) {
                byte[] bytes = value instanceof byte[] ? (byte[]) value
                        : value.toString().getBytes(StandardCharsets.UTF_8);
                record.headers().add(name, bytes);
            }
        });

        kafkaProducer.send(record);
    }
}
