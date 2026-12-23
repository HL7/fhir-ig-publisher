# frozen_string_literal: true

# The IG publisher's own jekyll plugin (see PublisherGenerator.runJekyll()).
#
# Jekyll keeps the output of every page, and every include with its parsed template, until the last page is rendered.
# In an IG that's GBs, and most includes are used by one page only. So a page is written as soon as it's rendered, and
# an include is only kept once it's used a second time. What jekyll produces is the same.
module IGPublisher
  def self.forget_template(site, path)
    renderer = site.liquid_renderer
    renderer.cache.delete(renderer.send(:normalize_path, path))
  end

  module WriteWhenRendered
    def render_regenerated(document, payload)
      super
      document.write_and_release if document.instance_of?(Jekyll::Page)
    end
  end

  module ReleasedPage
    def write_and_release
      return unless output && write?

      content_is_output = content == output
      write(site.dest)
      @released = destination(site.dest)
      @output = nil
      @content = nil if content_is_output
      IGPublisher.forget_template(site, path)
    rescue SystemCallError => e
      # a file from the last build is where the page's folder goes: jekyll removes it after rendering, then writes the page
      Jekyll.logger.debug "Written later:", "#{relative_path} (#{e.message})"
    end

    def write(dest)
      super unless @released
    end

    # another page can ask for these, through site.pages
    def output
      @output || read_released
    end

    def content
      @content || read_released
    end

    private

    def read_released
      File.read(@released, :encoding => Encoding::UTF_8) if @released
    end
  end

  module ReleasedInclude
    def render(context)
      super
    ensure
      unless @used
        @used = true
        @content = nil
        @template = nil
        IGPublisher.forget_template(site, path)
      end
    end
  end
end

# jekyll before 4.1 works differently, and is left as it is
if defined?(Jekyll::Inclusion)
  Jekyll::Site.prepend(IGPublisher::WriteWhenRendered)
  Jekyll::Page.prepend(IGPublisher::ReleasedPage)
  Jekyll::Inclusion.prepend(IGPublisher::ReleasedInclude)
end
