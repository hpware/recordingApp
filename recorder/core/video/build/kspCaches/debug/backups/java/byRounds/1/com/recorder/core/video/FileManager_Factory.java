package com.recorder.core.video;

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
public final class FileManager_Factory implements Factory<FileManager> {
  @Override
  public FileManager get() {
    return newInstance();
  }

  public static FileManager_Factory create() {
    return InstanceHolder.INSTANCE;
  }

  public static FileManager newInstance() {
    return new FileManager();
  }

  private static final class InstanceHolder {
    private static final FileManager_Factory INSTANCE = new FileManager_Factory();
  }
}
