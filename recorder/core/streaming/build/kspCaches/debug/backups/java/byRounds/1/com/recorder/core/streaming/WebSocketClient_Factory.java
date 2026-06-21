package com.recorder.core.streaming;

import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata("javax.inject.Singleton")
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
public final class WebSocketClient_Factory implements Factory<WebSocketClient> {
  @Override
  public WebSocketClient get() {
    return newInstance();
  }

  public static WebSocketClient_Factory create() {
    return InstanceHolder.INSTANCE;
  }

  public static WebSocketClient newInstance() {
    return new WebSocketClient();
  }

  private static final class InstanceHolder {
    private static final WebSocketClient_Factory INSTANCE = new WebSocketClient_Factory();
  }
}
