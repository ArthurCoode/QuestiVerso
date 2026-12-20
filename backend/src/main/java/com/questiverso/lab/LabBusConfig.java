package com.questiverso.lab;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.questiverso.scale.RedisSupport;

import io.lettuce.core.codec.ByteArrayCodec;
import io.lettuce.core.pubsub.RedisPubSubAdapter;
import io.lettuce.core.pubsub.StatefulRedisPubSubConnection;
import io.lettuce.core.api.StatefulRedisConnection;

@Configuration(proxyBeanMethods = false)
class LabBusConfig {

	@Bean
	LabBus labBus(RedisSupport redis) {
		if (!redis.enabled()) {
			return new LocalLabBus();
		}
		return new RedisLabBus(redis, UUID.randomUUID().toString());
	}

	static final class LocalLabBus implements LabBus {

		@Override
		public boolean distributed() {
			return false;
		}

		@Override
		public void publish(byte kind, UUID labId, byte[] payload) {
		}

		@Override
		public void listen(Listener listener) {
		}

	}

	static final class RedisLabBus implements LabBus {

		static final byte[] CHANNEL = "qv:labs".getBytes(StandardCharsets.UTF_8);

		private static final Logger log = LoggerFactory.getLogger(RedisLabBus.class);

		private final String instance;

		private final StatefulRedisConnection<byte[], byte[]> publisher;

		private final List<Listener> listeners = new CopyOnWriteArrayList<>();

		private final ExecutorService delivery = Executors.newSingleThreadExecutor(Thread.ofVirtual().factory());

		RedisLabBus(RedisSupport redis, String instance) {
			this.instance = instance;
			this.publisher = redis.client().connect(ByteArrayCodec.INSTANCE);
			StatefulRedisPubSubConnection<byte[], byte[]> subscriber = redis.client().connectPubSub(ByteArrayCodec.INSTANCE);
			subscriber.addListener(new RedisPubSubAdapter<>() {

				@Override
				public void message(byte[] channel, byte[] message) {
					delivery.execute(() -> deliver(message));
				}

			});
			subscriber.sync().subscribe(CHANNEL);
		}

		String instance() {
			return instance;
		}

		@Override
		public boolean distributed() {
			return true;
		}

		@Override
		public void publish(byte kind, UUID labId, byte[] payload) {
			byte[] origin = instance.getBytes(StandardCharsets.US_ASCII);
			ByteBuffer message = ByteBuffer.allocate(1 + 16 + 1 + origin.length + payload.length)
				.put(kind)
				.putLong(labId.getMostSignificantBits())
				.putLong(labId.getLeastSignificantBits())
				.put((byte) origin.length)
				.put(origin)
				.put(payload);
			publisher.async().publish(CHANNEL, message.array());
		}

		@Override
		public void listen(Listener listener) {
			listeners.add(listener);
		}

		private void deliver(byte[] bytes) {
			try {
				ByteBuffer message = ByteBuffer.wrap(bytes);
				byte kind = message.get();
				UUID labId = new UUID(message.getLong(), message.getLong());
				byte[] origin = new byte[message.get()];
				message.get(origin);
				String from = new String(origin, StandardCharsets.US_ASCII);
				if (from.equals(instance)) {
					return;
				}
				byte[] payload = new byte[message.remaining()];
				message.get(payload);
				listeners.forEach(listener -> listener.receive(kind, labId, from, payload));
			}
			catch (RuntimeException ex) {
				log.warn("Could not deliver a lab message from another instance", ex);
			}
		}

	}

}
