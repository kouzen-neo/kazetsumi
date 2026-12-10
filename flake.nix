{
  description = "Kazetsumi: Android manga downloader built around gallery-dl";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs =
    { nixpkgs, ... }:
    let
      # Linux x86_64, like the CI and Docker builds.
      systems = [ "x86_64-linux" ];
      forAllSystems = f: nixpkgs.lib.genAttrs systems (system: f system);

      # Same SDK parts as the Dockerfile and CI: compileSdk 37, build-tools 37.0.0, NDK 26.3.
      buildToolsVersion = "37.0.0";
      ndkVersion = "26.3.11579264";
    in
    {
      devShells = forAllSystems (
        system:
        let
          pkgs = import nixpkgs {
            inherit system;
            config = {
              allowUnfree = true;
              android_sdk.accept_license = true;
            };
          };
          android = pkgs.androidenv.composeAndroidPackages {
            platformVersions = [ "37.0" ];
            # 36.0.0 is the Android Gradle Plugin's default; the SDK in the store is read-only, so
            # Gradle cannot download it on demand.
            buildToolsVersions = [
              buildToolsVersion
              "36.0.0"
            ];
            includeNDK = true;
            ndkVersions = [ ndkVersion ];
            includeEmulator = false;
            includeSystemImages = false;
          };
          sdk = "${android.androidsdk}/libexec/android-sdk";
        in
        {
          default = pkgs.mkShell {
            packages = [
              android.androidsdk
              pkgs.jdk21
              # The engine's .pyc files must come from the same Python minor as the bundled CPython.
              pkgs.python314
              pkgs.curl
              pkgs.unzip
              pkgs.git
            ];
            ANDROID_HOME = sdk;
            ANDROID_SDK_ROOT = sdk;
            ANDROID_NDK_HOME = "${sdk}/ndk/${ndkVersion}";
            JAVA_HOME = pkgs.jdk21.home;
            # Gradle's own aapt2 download is dynamically linked and does not run on NixOS.
            GRADLE_OPTS = "-Dorg.gradle.project.android.aapt2FromMavenOverride=${sdk}/build-tools/${buildToolsVersion}/aapt2";
          };
        }
      );
    };
}
