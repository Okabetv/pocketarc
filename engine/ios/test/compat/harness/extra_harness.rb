
# --- test harness (scratch only, never committed) ---
module RdxHarness
	CMD = '/data/data/io.github.nelloascioneweb.retrodex/files/retrodex/cmd.rb'
	OUT = '/data/data/io.github.nelloascioneweb.retrodex/files/retrodex/cmd.out'
	@n = 0
	def self.tick
		@n += 1
		return unless @n % 20 == 0 && File.exist?(CMD)
		code = File.read(CMD)
		File.delete(CMD) rescue nil
		res = begin
			eval(code, TOPLEVEL_BINDING).inspect
		rescue Exception => e
			"#{e.class}: #{e.message}\n#{(e.backtrace || [])[0, 6].join("\n")}"
		end
		File.open(OUT, 'w') { |f| f.write(res.to_s) }
		System.puts("[Harness] #{res.to_s[0, 300]}") rescue nil
	end
end
class << Graphics
	alias_method :rdx_harness_update, :update
	def update(*a)
		RdxHarness.tick rescue nil
		rdx_harness_update(*a)
	end
end
module RdxHarness
	@tour = nil
	# Visits each map id: teleports to its middle, waits `wait` frames.
	def self.tour(ids, wait = 60)
		@tour = ids.dup
		@wait = wait
		@t = 0
		@cur = nil
		"tour of #{ids.length} maps"
	end
	def self.tour_tick
		return unless @tour
		@t += 1
		return if @t < @wait
		unless $scene.is_a?(Scene_Map)
			System.puts("[Tour] map #{@cur}: scene #{$scene.class}") if @t == @wait
			return if @t < @wait * 6
		end
		@t = 0
		if @tour.empty?
			System.puts('[Tour] done')
			@tour = nil
			return
		end
		@cur = @tour.shift
		begin
			m = load_data(sprintf('Data/Map%03d.rxdata', @cur))
			$game_temp.player_new_map_id = @cur
			$game_temp.player_new_x = m.width / 2
			$game_temp.player_new_y = m.height / 2
			$game_temp.player_new_direction = 2
			$game_temp.player_transferring = true
			$game_temp.message_window_showing = false rescue nil
			System.puts("[Tour] map #{@cur} #{m.width}x#{m.height} (#{@tour.length} left)")
		rescue Exception => e
			System.puts("[Tour] map #{@cur} skipped: #{e.class}: #{e.message}")
		end
	end
	class << self
		alias_method :tick0, :tick
		def tick
			tick0
			tour_tick rescue System.puts("[Tour] error #{$!.class}: #{$!.message}")
		end
	end
end
