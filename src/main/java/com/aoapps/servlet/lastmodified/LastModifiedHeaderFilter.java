/*
 * ao-servlet-last-modified - Automatically adds lastModified URL parameters to ensure latest resources always used.
 * Copyright (C) 2019, 2020, 2021, 2022, 2023, 2024, 2025, 2026  AO Industries, Inc.
 *     support@aoindustries.com
 *     7262 Bull Pen Cir
 *     Mobile, AL 36695
 *
 * This file is part of ao-servlet-last-modified.
 *
 * ao-servlet-last-modified is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * ao-servlet-last-modified is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with ao-servlet-last-modified.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.aoapps.servlet.lastmodified;

import com.aoapps.lang.Strings;
import com.aoapps.net.URIEncoder;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Adds <code><a href="https://developer.mozilla.org/en-US/docs/Web/HTTP/Headers/Cache-Control">cache-control</a></code>
 * and <code><a href="https://developers.google.com/search/docs/crawling-indexing/consolidate-duplicate-urls">Link: &lt;…&gt;; rel="canonical"</a></code>
 * headers to any request with a {@link LastModifiedServlet#LAST_MODIFIED_PARAMETER_NAME} parameter.
 * The headers are added before the filter chain is called.
 *
 * <p>This should be used for the {@link DispatcherType#REQUEST} dispatcher only.</p>
 *
 * <pre>Init Parameters:
 *    cache-control: The content of the <code>cache-control</code> header,
 *                   defaults to <code>{@value LastModifiedHeaderFilter#DEFAULT_CACHE_CONTROL}</code></pre>
 *
 * <p>See also:</p>
 *
 * <ol>
 *   <li><a href="https://developer.mozilla.org/en-US/docs/Web/HTTP/Headers/Cache-Control">Cache-Control - HTTP | MDN</a></li>
 *   <li><a href="https://web.dev/stale-while-revalidate">Keeping things fresh with stale-while-revalidate</a></li>
 *   <li><a href="https://ashton.codes/set-cache-control-max-age-1-year/">Why we set a `Cache-Control: Max-Age` of 1 year</a></li>
 *   <li><a href="https://developers.google.com/web/tools/lighthouse/audits/cache-policy?utm_source=lighthouse&amp;utm_medium=devtools">Uses inefficient cache policy on static assets</a></li>
 *   <li><a href="https://developers.google.com/search/docs/crawling-indexing/consolidate-duplicate-urls">How to Specify a Canonical with rel="canonical" and Other Methods</a></li>
 * </ol>
 *
 * @see  com.aoapps.hodgepodge.util.WildcardPatternMatcher  for supported patterns
 */
public class LastModifiedHeaderFilter implements Filter {

  /**
   * The default, very aggressive, <code>cache-control</code> header value.
   */
  // In order documented at https://developer.mozilla.org/en-US/docs/Web/HTTP/Headers/Cache-Control
  public static final String DEFAULT_CACHE_CONTROL =
      // Cacheability
      "public"
          // Expiration (1 year = 365.25 days)
          + ",max-age=31557600"
          // + ",s-maxage=31557600" // Use same value for proxies
          // max-stale is client request directive
          // + ",max-stale=31557600"
          // Skip stale on immutable
          // + ",stale-while-revalidate=31557600"
          // + ",stale-if-error=31557600"
          // Revalidation and reloading
          + ",immutable";

  private String cacheControl;

  @Override
  public void init(FilterConfig config) {
    String cacheControlParam = Strings.trimNullIfEmpty(config.getInitParameter("cache-control"));
    if (cacheControlParam == null) {
      // Compatibility with old parameter case
      cacheControlParam = Strings.trimNullIfEmpty(config.getInitParameter("Cache-Control"));
    }
    this.cacheControl = (cacheControlParam == null) ? DEFAULT_CACHE_CONTROL : cacheControlParam;
  }

  @Override
  public void doFilter(
      ServletRequest request,
      ServletResponse response,
      FilterChain chain
  ) throws IOException, ServletException {
    if (
        // Must be HTTP request
        (request instanceof HttpServletRequest)
            && (response instanceof HttpServletResponse)
    ) {
      HttpServletRequest httpRequest = (HttpServletRequest) request;
      String lastModified = httpRequest.getParameter(LastModifiedServlet.LAST_MODIFIED_PARAMETER_NAME);
      if (lastModified != null && !lastModified.isEmpty()) {
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        httpResponse.setHeader("cache-control", cacheControl);
        // The canonical URL is the request URL without any query string.  lastModified headers are typically added to
        // static file-based resources, and thus the canonical URL is a direct reference to the file.  The presence of
        // any other parameters is not considered.
        final String pre = "<";
        final String post = ">; rel=\"canonical\"";
        StringBuffer requestUrl = httpRequest.getRequestURL();
        StringBuilder canonicalHeader = new StringBuilder(pre.length() + requestUrl.length() + post.length());
        canonicalHeader.append(pre);
        URIEncoder.encodeURI(requestUrl.toString(), canonicalHeader);
        canonicalHeader.append(post);
        httpResponse.setHeader("Link", canonicalHeader.toString());
      }
    }
    chain.doFilter(request, response);
  }

  @Override
  public void destroy() {
    // Do nothing
  }
}
