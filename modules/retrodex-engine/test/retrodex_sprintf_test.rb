# Tests for the retrodex-sprintf section of the engine preload
# (modules/retrodex-engine/android/src/main/assets/retrodex/win32_wrap.rb).
# Run: ruby modules/retrodex-engine/test/retrodex_sprintf_test.rb
require "minitest/autorun"

PRELOAD = File.expand_path("../android/src/main/assets/retrodex/win32_wrap.rb", __dir__)
eval(File.read(PRELOAD)[/^# >>> retrodex-sprintf.*?^# <<< retrodex-sprintf$/m] || raise("retrodex-sprintf not found"), TOPLEVEL_BINDING, PRELOAD)

class RetrodexSprintfTest < Minitest::Test
  # This Gym of Mine 4.2.3, PScreen_Summary line 732.
  def test_trailing_percent_as_ruby_18
    assert_equal "95%", sprintf("%d%", 95)
    assert_equal "95%", format("%d%", 95)
    assert_equal "95%", "%d%" % 95
  end

  def test_valid_formats_unchanged
    assert_equal "95%", sprintf("%d%%", 95)
    assert_equal "007", sprintf("%03d", 7)
    assert_equal "a-b", "%s-%s" % ["a", "b"]
  end

  def test_other_errors_still_raise
    assert_raises(ArgumentError) { sprintf("%d", "x") }
    assert_raises(ArgumentError) { sprintf("%z", 1) }
  end
end
