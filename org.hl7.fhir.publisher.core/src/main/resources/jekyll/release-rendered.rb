# frozen_string_literal: true

# The IG publisher's own jekyll plugin (see PublisherGenerator.runJekyll()).
#
# Jekyll keeps the output of every page, and every include with its parsed template, until the last page is rendered.
# In an IG that's GBs, and most includes are used by one page only. So a page is written as soon as it's rendered, and
# a large include is only kept once a second page uses it. What jekyll produces is the same.
module IGPublisher
  LARGE = 20_000 # bytes. Smaller includes don't add up to much, and would be parsed again for a second page

  module ReleaseWhenRendered
    def render_regenerated(document, payload)
      super
      document.write_and_release if document.instance_of?(Jekyll::Page)
    ensure
      # not before the page is done: liquid's cycle tells its uses on a page apart by the parsed template
      new_includes.each(&:release)
      new_includes.clear
    end

    def new_includes
      @new_includes ||= []
    end
  end

  module ReleasedPage
    def write_and_release
      return unless output && write?

      content_is_output = content == output
      write(site.dest)
      @released = destination(site.dest)
      self.output = nil
      self.content = nil if content_is_output
    rescue SystemCallError => e
      # a file from the last build is where the page's folder goes: jekyll removes it after rendering, then writes the page
      Jekyll.logger.debug "Written later:", "#{relative_path} (#{e.message})"
    end

    def write(dest)
      super unless @released
    end

    # Another page can ask for this, through site.pages. One that does usually asks for all of them, and is one of many
    # pages that do, so from then on it's kept
    def content
      @content ||= @released && File.read(@released, :mode => "rb", :encoding => Encoding::UTF_8)
    end
  end

  module ReleasedInclude
    def render(context)
      site.new_includes << self unless @used
      @used = true
      super
    end

    def release
      return unless @content && @content.bytesize >= LARGE

      @content = nil
      @template = nil
      renderer = site.liquid_renderer
      renderer.cache.delete(renderer.send(:normalize_path, path))
    end
  end
end

# jekyll before 4.1 works differently, and is left as it is
if defined?(Jekyll::Inclusion)
  Jekyll::Site.prepend(IGPublisher::ReleaseWhenRendered)
  Jekyll::Page.prepend(IGPublisher::ReleasedPage)
  Jekyll::Inclusion.prepend(IGPublisher::ReleasedInclude)
end
