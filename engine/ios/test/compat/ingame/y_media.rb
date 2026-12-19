module QA
	def self.media_files(dir, re)
		Dir.glob(dir + '/**/*').map { |f| f.dup.force_encoding('UTF-8') }.select { |f| f.valid_encoding? && f =~ re && File.file?(f) }.sort
	end
	def self.part_audio
		bg = %w[BGM ME BGS].flat_map { |d| media_files("Audio/#{d}", /\.(ogg|mp3|wav|mid|midi|wma|flac|opus)\z/i) }
		log('audio', "# musica #{bg.length}")
		bg = [] if CFG[:se]
		bg.each_with_index do |f, i|
			log('cur', f)
			n = f.sub(/\.[^.\/]+\z/, '')
			System.puts("[QA] A #{f}")
			begin
				Audio.bgm_stop; Audio.bgm_play(n, 100, 100)
				pos = 0
				25.times { Graphics.qa_update; pos = (Audio.bgm_pos rescue -1); break if pos != 0 }
				log('audio', "BGM #{f}\tpos #{pos}") if pos <= 0
			rescue Exception => e
				log('audio', "BGM #{f}\t#{err(e)}")
			end
		end
		Audio.bgm_stop
		se = media_files('Audio/SE', /\.(ogg|mp3|wav|mid|midi|wma|flac|opus)\z/i)
		se = se.select { |f| f =~ Regexp.new(CFG[:se]) } if CFG[:se]
		big, se = se.partition { |f| File.size(f) > 1_500_000 } unless CFG[:big]
		(big || []).each { |f| log('audio', "# grande #{f} #{File.size(f)}") }
		log('audio', "# suoni #{se.length}")
		se.each_with_index do |f, i|
			log('cur', f) if i % 50 == 0 || CFG[:se]
			System.puts("[QA] A #{f}")
			begin
				t0 = Process.clock_gettime(Process::CLOCK_MONOTONIC)
				Audio.se_play(f.sub(/\.[^.\/]+\z/, ''), 60, 100)
				dt = Process.clock_gettime(Process::CLOCK_MONOTONIC) - t0
				log('audio', "SE lento #{f} #{dt.round(1)} s") if dt > 0.5 || CFG[:big]
			rescue Exception => e
				log('audio', "SE #{f}\t#{err(e)}")
			end
			Graphics.qa_update if i % 5 == 0
		end
		Audio.se_stop
		log('audio', '# fine')
	end
	def self.part_images
		im = media_files('Graphics', /\.(png|gif|jpe?g|bmp)\z/i)
		log('images', "# immagini #{im.length}")
		im.each_with_index do |f, i|
			log('cur', f) if i % 50 == 0
			System.puts("[QA] I #{f}") if i % 50 == 0
			begin
				b = Bitmap.new(f)
				log('images', "#{f}\tdim #{b.width}x#{b.height}") if b.width <= 1 && b.height <= 1
				b.dispose
			rescue Exception => e
				log('images', "#{f}\t#{f.bytes.include?(0xCC) ? 'NFD ' : ''}#{err(e)}")
			end
			(Graphics.qa_update; GC.start if i % 1000 == 0) if i % 100 == 0
		end
		log('images', '# fine')
	end
end
