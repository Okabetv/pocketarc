module QA
	def self.part_snap
		setup_game
		tour_map(CFG[:snapmap] || 2)
		b = Graphics.snap_to_bitmap
		log('snap', "#{b.inspect} #{b && b.width}x#{b && b.height} gioco #{Graphics.width}x#{Graphics.height} factor #{$ResizeFactor} off #{$ResizeOffsetX},#{$ResizeOffsetY}")
		b.to_file(File.join(OUT, 'snap.png')) if b
	end
end
