RetrodexSilentMidi.define_singleton_method(:silent?) { |*a| false }
# test: play one BGM and log the position
RetrodexSource.patch_file('145_PSystem_System.rb', 'QA: language', [["  return Kernel.pbShowCommands(nil,commands)\n", "  return 0\n"]])
$atest_done = false
class << Graphics
	alias_method :atest_update, :update
	def update(*a)
		r = atest_update(*a)
		unless $atest_done
			$atest_done = true
			%w[begin blank campus\ aceron].each do |n|
				t0 = Process.clock_gettime(Process::CLOCK_MONOTONIC)
				System.puts("[AT] play #{n}")
				Audio.bgm_stop; System.puts("[AT] stopped"); Audio.bgm_play("Audio/BGM/#{n}", 100, 100)
				System.puts("[AT] returned after #{(Process.clock_gettime(Process::CLOCK_MONOTONIC) - t0).round(2)} s")
				30.times { atest_update }
				System.puts("[AT] pos #{Audio.bgm_pos rescue $!}")
			end
		end
		r
	end
end
