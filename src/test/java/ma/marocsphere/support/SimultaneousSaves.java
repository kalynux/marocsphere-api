package ma.marocsphere.support;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.mongodb.core.mapping.event.AbstractMongoEventListener;
import org.springframework.data.mongodb.core.mapping.event.BeforeSaveEvent;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Calls that save the same document at the same moment. Left to the scheduler, two calls often
 * run one after the other and nothing collides: here each one waits, just before it writes, until
 * all of them have read the document, so exactly one write can win.
 */
public final class SimultaneousSaves {

	private SimultaneousSaves() {
	}

	/** Runs the calls together and gives their answers, in the same order. */
	public static <T> List<ResultActions> run(ConfigurableApplicationContext context, Class<T> document,
			List<Callable<ResultActions>> calls) throws Exception {
		CyclicBarrier allRead = new CyclicBarrier(calls.size());
		AbstractMongoEventListener<Object> gate = new AbstractMongoEventListener<>() {
			@Override
			public void onBeforeSave(BeforeSaveEvent<Object> event) {
				if (document.isInstance(event.getSource())) {
					try {
						allRead.await(20, TimeUnit.SECONDS);
					}
					catch (Exception ex) {
						throw new IllegalStateException("The other call never came to its save", ex);
					}
				}
			}
		};
		context.addApplicationListener(gate);
		try (ExecutorService pool = Executors.newFixedThreadPool(calls.size())) {
			List<Future<ResultActions>> running = new ArrayList<>();
			for (Callable<ResultActions> call : calls) {
				running.add(pool.submit(call));
			}
			List<ResultActions> answers = new ArrayList<>();
			for (Future<ResultActions> f : running) {
				answers.add(f.get(60, TimeUnit.SECONDS));
			}
			return answers;
		}
		finally {
			context.removeApplicationListener(gate);
		}
	}
}
