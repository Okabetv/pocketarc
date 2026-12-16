# Tests for the Discord fallback in the engine preload
# (modules/retrodex-engine/android/src/main/assets/retrodex/win32_wrap.rb,
# section "retrodex-discord"). Run: ruby modules/retrodex-engine/test/retrodex_discord_test.rb
require "minitest/autorun"
require "tmpdir"

module System
  LOG = []
  def self.puts(s) LOG << s.to_s end
end

PRELOAD = File.expand_path("../android/src/main/assets/retrodex/win32_wrap.rb", __dir__)
src = File.read(PRELOAD)
section = src[/^# >>> retrodex-discord.*?^# <<< retrodex-discord$/m] or raise "retrodex-discord section not found"
eval(section, TOPLEVEL_BINDING, PRELOAD)

class RetrodexDiscordTest < Minitest::Test
  # Like Pokemon Reborn: a Windows DLL named discord.so on the load path.
  def test_windows_dll_becomes_offline_discord
    Dir.mktmpdir do |dir|
      File.binwrite(File.join(dir, "discord.so"), "MZ\x90\x00not an ELF file")
      $LOAD_PATH.push(dir)
      begin
        assert_equal false, require("discord")
      ensure
        $LOAD_PATH.delete(dir)
      end
    end
    assert_equal false, Discord.connected?
    assert_equal false, Discord.connect(123)
    assert_nil Discord.update
    assert_nil Discord.update_activity(details: "x")
    assert_nil Discord.disconnect
    assert System::LOG.any? { |l| l.include?("Discord") }
  end

  def test_other_missing_libraries_still_raise
    assert_raises(LoadError) { require "retrodex_no_such_library" }
  end

  def test_real_libraries_still_load
    assert require("set") || true
    assert defined?(Set)
  end
end
