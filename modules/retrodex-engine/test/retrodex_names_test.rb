# Tests for the repair of accented file names in the engine preload
# (win32_wrap.rb, section "retrodex-names").
# Run: ruby modules/retrodex-engine/test/retrodex_names_test.rb
require "minitest/autorun"
require "tmpdir"
require "fileutils"
require "zlib"

module System
  LOG = []
  RELOADS = []
  def self.puts(s) LOG << s.to_s end
  def self.reload_cache; RELOADS << true end
end

PRELOAD = File.expand_path("../android/src/main/assets/retrodex/win32_wrap.rb", __dir__)
SECTION = File.read(PRELOAD, encoding: "UTF-8")[/^# >>> retrodex-names.*?^# <<< retrodex-names$/m] or raise "section not found"
Dir.mktmpdir { |d| Dir.chdir(d) { eval(SECTION, TOPLEVEL_BINDING, PRELOAD) } }

class RetrodexNamesTest < Minitest::Test
  def setup
    @old = Dir.pwd
    @dir = Dir.mktmpdir("retrodex-names")
    Dir.chdir(@dir)
    FileUtils.mkdir_p(%w[Data Graphics/Characters])
    System::RELOADS.clear
  end

  def teardown
    Dir.chdir(@old)
    FileUtils.rm_rf(@dir)
  end

  def data(*names, file: "Map001.rxdata")
    File.binwrite("Data/#{file}", Marshal.dump(names))
  end

  def char(name) "Graphics/Characters/#{name}" end

  def test_renames_from_game_data_and_reloads
    data("Propriétaire", "propriétaire")
    File.write(char("Propri�taire.png"), "img")
    RetrodexNames.repair
    assert_equal ["Propriétaire.png"], Dir.children("Graphics/Characters")
    assert_equal "img", File.read(char("Propriétaire.png"))
    assert_equal 1, System::RELOADS.size
  end

  def test_name_found_only_in_scripts
    data(file: "Map001.rxdata")
    File.binwrite("Data/Scripts.rxdata", Marshal.dump([[1, "Main", Zlib::Deflate.deflate('x = "héricendre"')]]))
    File.write(char("h�ricendre.png"), "")
    RetrodexNames.repair
    assert_equal ["héricendre.png"], Dir.children("Graphics/Characters")
  end

  def test_name_found_only_in_a_plugin_file
    File.binwrite("Data/pokemon.ebdx", "BGM = Battle Cré\r\n")
    File.write(char("Battle Cr\uFFFD.png"), "")
    RetrodexNames.repair
    assert_equal ["Battle Cré.png"], Dir.children("Graphics/Characters")
  end

  def test_leaves_doubtful_and_unknown_names
    data("Pré", "Prè")
    File.write(char("Pr�.png"), "")
    File.write(char("Altro�.png"), "")
    RetrodexNames.repair
    assert_equal ["Altro�.png", "Pr�.png"], Dir.children("Graphics/Characters").sort
    assert_empty System::RELOADS
  end

  def test_never_overwrites_an_existing_file
    data("Vélo")
    File.write(char("Vélo.png"), "good")
    File.write(char("V�lo.png"), "old")
    RetrodexNames.repair
    assert_equal "good", File.read(char("Vélo.png"))
  end

  def test_broken_folder
    data("Forêt")
    FileUtils.mkdir_p("Graphics/For�t")
    File.write("Graphics/For�t/a.png", "")
    RetrodexNames.repair
    assert File.exist?("Graphics/Forêt/a.png")
  end

  def test_runs_again_only_after_a_new_import
    data("Vélo")
    File.write("retrodex.json", "{}")
    RetrodexNames.repair
    File.write(char("V�lo.png"), "")
    RetrodexNames.repair
    refute File.exist?(char("Vélo.png"))
    File.utime(Time.now + 60, Time.now + 60, "retrodex.json")
    RetrodexNames.repair
    assert File.exist?(char("Vélo.png"))
  end
end
