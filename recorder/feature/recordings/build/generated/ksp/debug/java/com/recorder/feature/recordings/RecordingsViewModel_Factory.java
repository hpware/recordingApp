package com.recorder.feature.recordings;

import com.recorder.core.video.FileManager;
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
public final class RecordingsViewModel_Factory implements Factory<RecordingsViewModel> {
  private final Provider<FileManager> fileManagerProvider;

  public RecordingsViewModel_Factory(Provider<FileManager> fileManagerProvider) {
    this.fileManagerProvider = fileManagerProvider;
  }

  @Override
  public RecordingsViewModel get() {
    return newInstance(fileManagerProvider.get());
  }

  public static RecordingsViewModel_Factory create(Provider<FileManager> fileManagerProvider) {
    return new RecordingsViewModel_Factory(fileManagerProvider);
  }

  public static RecordingsViewModel newInstance(FileManager fileManager) {
    return new RecordingsViewModel(fileManager);
  }
}
