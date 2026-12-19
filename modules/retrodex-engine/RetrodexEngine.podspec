require 'json'
require 'fileutils'
require 'open-uri'

# iOS side of the Retrodex engine module: the mkxp-z engine (one static
# library built by .github/workflows/engine-ios.yml) plus the Swift/ObjC code
# that starts a game on top of the React Native app.
#
# The engine library is downloaded from the GitHub release named in
# engine/IOS_RELEASE when CocoaPods reads this file (like build.gradle does
# for Android). Set RETRODEX_IOS_ENGINE_DIR to use a local build instead.

module_dir = __dir__
repo_dir = File.expand_path('../..', module_dir)
engine_tag = ENV['RETRODEX_IOS_ENGINE_TAG'] ||
  "engine-ios-#{File.read(File.join(repo_dir, 'engine', 'IOS_RELEASE')).strip}"
engine_dir = File.join(module_dir, 'ios', 'Engine')
xcframework = File.join(engine_dir, 'RetrodexMkxpz.xcframework')
stamp = File.join(engine_dir, '.tag')

local = ENV['RETRODEX_IOS_ENGINE_DIR']
if local && !local.empty?
  # A folder with sim/ and/or device/ subfolders (engine-ios-*.tar.gz contents).
  FileUtils.rm_rf(engine_dir)
  FileUtils.mkdir_p(engine_dir)
  libs = %w[sim device].map { |p| File.join(local, p, 'libretrodex-engine.a') }.select { |f| File.file?(f) }
  system('xcodebuild', '-create-xcframework', *libs.flat_map { |l| ['-library', l] }, '-output', xcframework) or
    raise 'Retrodex: xcodebuild -create-xcframework failed'
  rb = Dir[File.join(local, '*', 'rbconfig.rb')].first
  FileUtils.cp(rb, File.join(engine_dir, 'rbconfig.rb')) if rb
  File.write(stamp, 'local')
elsif !(File.directory?(xcframework) && File.file?(stamp) && File.read(stamp) == engine_tag)
  FileUtils.rm_rf(engine_dir)
  FileUtils.mkdir_p(engine_dir)
  libs = []
  %w[sim device].each do |platform|
    url = "https://github.com/nelloascioneweb/retrodex/releases/download/#{engine_tag}/engine-ios-#{platform}.tar.gz"
    dest = File.join(engine_dir, platform)
    FileUtils.mkdir_p(dest)
    archive = File.join(engine_dir, "#{platform}.tar.gz")
    begin
      Pod::UI.puts "Retrodex: downloading the iOS engine (#{platform}) from #{url}"
      URI.open(url, 'rb') { |src| File.binwrite(archive, src.read) }
    rescue OpenURI::HTTPError => e
      Pod::UI.warn "Retrodex: #{platform} engine not available (#{e.message})"
      next
    end
    system('tar', '-xzf', archive, '-C', dest) or raise "Retrodex: cannot unpack #{archive}"
    FileUtils.rm_f(archive)
    libs << File.join(dest, 'libretrodex-engine.a')
    rb = Dir[File.join(dest, '**', 'rbconfig.rb')].first
    FileUtils.cp(rb, File.join(engine_dir, 'rbconfig.rb')) if rb && !File.file?(File.join(engine_dir, 'rbconfig.rb'))
  end
  raise "Retrodex: no iOS engine found in release #{engine_tag}" if libs.empty?
  system('xcodebuild', '-create-xcframework', *libs.flat_map { |l| ['-library', l] }, '-output', xcframework) or
    raise 'Retrodex: xcodebuild -create-xcframework failed'
  %w[sim device].each { |p| FileUtils.rm_f(File.join(engine_dir, p, 'libretrodex-engine.a')) }
  File.write(stamp, engine_tag)
end

Pod::Spec.new do |s|
  s.name           = 'RetrodexEngine'
  s.version        = '0.1.0'
  s.summary        = 'mkxp-z engine for Retrodex (iOS)'
  s.description    = 'Runs RPG Maker XP/VX/VX Ace games with mkxp-z inside the Retrodex app.'
  s.license        = 'GPL-3.0-or-later'
  s.author         = 'Retrodex'
  s.homepage       = 'https://github.com/nelloascioneweb/retrodex'
  s.platforms      = { :ios => '16.4' }
  s.swift_version  = '5.9'
  s.source         = { git: 'https://github.com/nelloascioneweb/retrodex.git' }
  s.static_framework = true

  s.dependency 'ExpoModulesCore'
  s.dependency 'ZIPFoundation', '~> 0.9.19'

  s.source_files = 'ios/*.{h,m,mm,swift}'
  s.public_header_files = 'ios/RetrodexGameLauncher.h'
  s.vendored_frameworks = 'ios/Engine/RetrodexMkxpz.xcframework'
  s.resource_bundles = {
    'RetrodexEngineAssets' => [
      'android/src/main/assets/retrodex/win32_wrap.rb',
      'ios/Engine/rbconfig.rb'
    ]
  }
  s.frameworks = %w[
    UIKit Foundation QuartzCore OpenGLES Metal CoreGraphics CoreMotion CoreHaptics
    GameController AVFoundation AudioToolbox CoreAudio CoreBluetooth CoreFoundation
    CFNetwork Security PhotosUI UniformTypeIdentifiers
  ]
  s.libraries = %w[c++ z bz2 iconv]
  s.pod_target_xcconfig = {
    'DEFINES_MODULE' => 'YES',
    'SWIFT_COMPILATION_MODE' => 'wholemodule',
    'CLANG_CXX_LANGUAGE_STANDARD' => 'c++17'
  }
end
