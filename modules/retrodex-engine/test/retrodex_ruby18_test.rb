# Tests for the Ruby 1.8 syntax fixes in the engine preload
# (modules/retrodex-engine/android/src/main/assets/retrodex/win32_wrap.rb,
# module RetrodexRuby18). Run: ruby modules/retrodex-engine/test/retrodex_ruby18_test.rb
require "minitest/autorun"

module System
  LOG = []
  def self.puts(s) LOG << s.to_s end
end

PRELOAD = File.expand_path("../android/src/main/assets/retrodex/win32_wrap.rb", __dir__)
section = File.read(PRELOAD)[/^module RetrodexRuby18\n.*?^end\n/m] or raise "RetrodexRuby18 not found"
eval(section, TOPLEVEL_BINDING, PRELOAD)

class RetrodexRuby18Test < Minitest::Test
  def fix(src)
    r = RetrodexRuby18.fix_script(src, "test")
    r && r[0]
  end

  def compiles?(src)
    RubyVM::InstructionSequence.compile(src)
    true
  rescue SyntaxError
    false
  end

  def test_when_colon
    src = "case x\nwhen 0: # dialtone\n  a\nwhen 1: b(\"a:b\")\nwhen :sym then c\nwhen Foo::Bar then d\nwhen (y ? 1 : 2) then e\nwhen ?a: f\nend\n"
    out = fix(src)
    assert compiles?(out)
    assert_includes out, "when 0 then # dialtone"
    assert_includes out, "when 1 then b(\"a:b\")"
    assert_includes out, "when ?a then f"
    assert_includes out, "when :sym then c"
  end

  def test_valid_scripts_are_untouched
    assert_nil fix("case x\nwhen 1 then 2\nend\nz = a ? b : c\n")
    assert_nil fix("begin\n  x\nrescue\n  retry\nend\n")
    assert_nil fix("r = /[\\x00-\\x1f]/\n")
  end

  def test_retry_in_loop_becomes_next
    src = "def f\n  loop do\n    if a\n      b\n    end\n    retry if c==false\n  end\nend\n"
    out = fix(src)
    assert compiles?(out)
    assert_includes out, "    next if c==false"
  end

  def test_retry_in_other_iterator_is_left
    src = "def f\n  [1].each do |x|\n    retry if x\n  end\nend\n"
    assert_nil fix(src)
  end

  def test_high_hex_escape_in_regexp
    src = "r = /\"[^\"\\\\\\n\\r\\x00-\\x1f\\x7f-\\x9f]*\"/ \#\"\n"
    refute compiles?(src)
    out = fix(src)
    assert compiles?(out)
    assert_includes out, "\\x7f-\\u009F"
    assert_match Regexp.new(eval(out[/\/.*\//])), "\"ok\""
  end
end
