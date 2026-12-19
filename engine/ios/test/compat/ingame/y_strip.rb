module QA
	def self.part_strip
		setup_game
		tour_map(32); frames(20)
		log('strip', "max_size #{Bitmap.max_size rescue $!.inspect} max_mega #{Bitmap.method_defined?(:mega?)}")
		%w[CHARIZARD_0 GREATTUSK_0 CLODSIRE_0 MIRAIDON_0 SWAMPERT_1 IRONMOTH_0 PIKACHU_0].each do |n|
			begin
				sp, f = n.split('_'); f = f.to_i
				file = GameData::Species.front_sprite_filename(sp.to_sym, f)
				file = 'Graphics/Pokemon/Front/CORVIKNIGHT_gmax.png' if n == 'PIKACHU_0'
				ab = GameData::Species.sprite_bitmap(sp.to_sym, f)
				b = ab.bitmap
				raw = Bitmap.new(file)
				log('strip', "#{n}\t#{file}\traw #{raw.width}x#{raw.height} mega #{(raw.mega? rescue '?')} \tab #{ab.class} #{b.width}x#{b.height} mega #{(b.mega? rescue '?')} len #{(ab.length rescue '?')}")
				v = Viewport.new(0, 0, Graphics.width, Graphics.height); v.z = 999999
				bg = Sprite.new(v); bg.bitmap = Bitmap.new(Graphics.width, Graphics.height); bg.bitmap.fill_rect(bg.bitmap.rect, Color.new(80, 120, 80))
				fr = Bitmap.new(raw.height, raw.height); fr.blt(0, 0, raw, Rect.new(0, 0, raw.height, raw.height))
				s1 = Sprite.new(v); s1.x = 20; s1.y = 40; s1.bitmap = fr
				s2 = PokemonSprite.new(v) rescue nil
				if s2
					s2.setOffset(PictureOrigin::TOP_LEFT) rescue nil
					s2.x = 260; s2.y = 40
					s2.setPokemonBitmap(make(sp.to_sym, 50).tap { |pk| pk.form = f if f > 0 })
				end
				300.times { (s2.update rescue nil); Graphics.qa_update }
				log("strip", "mostrato")
				[s1, s2, bg, v].each { |x| x.dispose rescue nil }
			rescue Exception => e
				log('strip', "#{n}\t#{err(e)}")
			end
		end
	end
end
