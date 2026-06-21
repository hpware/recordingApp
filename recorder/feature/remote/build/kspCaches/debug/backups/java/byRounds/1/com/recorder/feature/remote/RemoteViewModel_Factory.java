package com.recorder.feature.remote;

import com.recorder.core.bluetooth.BleConnectionManager;
import com.recorder.core.bluetooth.WebSocketClient;
import com.recorder.core.streaming.StreamManager;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata
@QualifierMetadata
@DaggerGenerated
@Generated(
    value = "dagger.internal.codegen.ComponentProcessor",
    comments = "https://dagger.dev"
)
@SuppressWarnings({
    "unchecked",
    "rawtypes",
    "KotlinInternal",
    "KotlinInternalInJava",
    "cast",
    "deprecation",
    "nullness:initialization.field.uninitialized"
})
public final class RemoteViewModel_Factory implements Factory<RemoteViewModel> {
  private final Provider<BleConnectionManager> bleConnectionManagerProvider;

  private final Provider<WebSocketClient> webSocketClientProvider;

  private final Provider<StreamManager> streamManagerProvider;

  public RemoteViewModel_Factory(Provider<BleConnectionManager> bleConnectionManagerProvider,
      Provider<WebSocketClient> webSocketClientProvider,
      Provider<StreamManager> streamManagerProvider) {
    this.bleConnectionManagerProvider = bleConnectionManagerProvider;
    this.webSocketClientProvider = webSocketClientProvider;
    this.streamManagerProvider = streamManagerProvider;
  }

  @Override
  public RemoteViewModel get() {
    return newInstance(bleConnectionManagerProvider.get(), webSocketClientProvider.get(), streamManagerProvider.get());
  }

  public static RemoteViewModel_Factory create(
      Provider<BleConnectionManager> bleConnectionManagerProvider,
      Provider<WebSocketClient> webSocketClientProvider,
      Provider<StreamManager> streamManagerProvider) {
    return new RemoteViewModel_Factory(bleConnectionManagerProvider, webSocketClientProvider, streamManagerProvider);
  }

  public static RemoteViewModel newInstance(BleConnectionManager bleConnectionManager,
      WebSocketClient webSocketClient, StreamManager streamManager) {
    return new RemoteViewModel(bleConnectionManager, webSocketClient, streamManager);
  }
}
