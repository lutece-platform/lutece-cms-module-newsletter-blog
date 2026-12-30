/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.newsletter.modules.blog.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.sql.Timestamp;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.newsletter.business.NewsLetter;
import fr.paris.lutece.plugins.newsletter.business.NewsLetterHome;
import fr.paris.lutece.plugins.newsletter.business.topic.NewsletterTopic;
import fr.paris.lutece.plugins.newsletter.modules.blog.business.NewsletterBlog;
import fr.paris.lutece.plugins.newsletter.modules.blog.business.NewsletterBlogHome;
import fr.paris.lutece.plugins.newsletter.modules.blog.service.NewsletterBlogService;
import fr.paris.lutece.plugins.newsletter.modules.blog.service.NewsletterBlogTopicService;
import fr.paris.lutece.plugins.newsletter.service.NewsletterPlugin;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;

/**
 * The url of the links of the posts in the content of a newsletter
 */
public class NewsletterBlogUrlTest extends LuteceTestCase
{
    private static final String PROPERTY_ALLOWED_HOSTS = "lutece.security.allowedHosts";
    private static final String PROPERTY_PROD_URL = "lutece.prod.url";
    private static final String PROD_URL = "https://prod.example.test/site";
    private static final String LISTED_HOST = "www.example.test";
    private static final String OTHER_HOST = "other.example.test";
    private static final String KEY_URL_UNKNOWN = "module.newsletter.blog.message.siteUrlUnknown";
    private static final String KEY_NO_TEMPLATE = "module.newsletter.blog.message.noDocumentTemplate";
    private static final int ID_TOPIC = 987653;

    @BeforeEach
    @AfterEach
    public void clearUrls( )
    {
        System.clearProperty( PROPERTY_ALLOWED_HOSTS );
        System.clearProperty( PROPERTY_PROD_URL );
        LocalVariables.setLocal( null, null, null );
    }

    /**
     * Without the url of the site, the insertion of posts is refused before anything else
     */
    @Test
    public void testInsertionWithoutTheUrlOfTheSite( )
    {
        System.setProperty( PROPERTY_ALLOWED_HOSTS, LISTED_HOST );
        assertEquals( KEY_URL_UNKNOWN, insert( OTHER_HOST ) );

        // the url is known: the next check answers, no template is chosen
        assertEquals( KEY_NO_TEMPLATE, insert( LISTED_HOST ) );
        System.setProperty( PROPERTY_PROD_URL, PROD_URL );
        assertEquals( KEY_NO_TEMPLATE, insert( OTHER_HOST ) );

        // without list of hosts, nothing changes
        clearUrls( );
        assertEquals( KEY_NO_TEMPLATE, insert( OTHER_HOST ) );
    }

    /**
     * The posts of a topic have the url of the configuration, or the one of the request of the screen when its host is listed
     */
    @Test
    public void testUrlOfTheGeneratedTopic( ) throws Exception
    {
        System.setProperty( PROPERTY_ALLOWED_HOSTS, LISTED_HOST );
        String strUrl = generate( LISTED_HOST );
        assertTrue( strUrl.startsWith( "http://" + LISTED_HOST ), strUrl );
        assertEquals( "", generate( OTHER_HOST ) );

        System.setProperty( PROPERTY_PROD_URL, PROD_URL );
        assertEquals( PROD_URL + "/", generate( OTHER_HOST ) );
    }

    private static MockHttpServletRequest newRequest( String strHost )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setServerName( strHost );
        request.addHeader( "Host", strHost );

        return request;
    }

    /**
     * Inserts posts without choosing a template
     *
     * @return the key of the message
     */
    private String insert( String strHost )
    {
        MockHttpServletRequest request = newRequest( strHost );
        AdminUserUtils.registerAdminUser( request, new AdminUser( ) );
        new NewsletterDocumentServiceJspBean( ).doInsert( request );

        AdminMessage message = AdminMessageService.getMessage( request );
        assertNotNull( message );

        for ( String strKey : new String [ ] {
                KEY_URL_UNKNOWN, KEY_NO_TEMPLATE
        } )
        {
            for ( Locale locale : new Locale [ ] {
                    Locale.FRENCH, Locale.ENGLISH
            } )
            {
                String strText = I18nService.getLocalizedString( strKey, locale );
                assertTrue( !strText.isEmpty( ) && !strText.equals( strKey ), strKey );

                if ( strText.equals( message.getText( locale ) ) )
                {
                    return strKey;
                }
            }
        }

        return message.getText( Locale.ENGLISH );
    }

    /**
     * Generates the content of a topic with a service that gives the url it receives
     */
    private String generate( String strHost ) throws Exception
    {
        Plugin plugin = PluginService.getPlugin( NewsletterPlugin.PLUGIN_NAME );
        NewsLetter newsletter = new NewsLetter( );
        newsletter.setName( "blog url test" );
        newsletter.setDateLastSending( new Timestamp( System.currentTimeMillis( ) ) );
        newsletter.setWorkgroup( "all" );
        newsletter.setUnsubscribe( "TRUE" );
        NewsLetterHome.create( newsletter, plugin );

        NewsletterBlog blogTopic = new NewsletterBlog( );
        blogTopic.setId( ID_TOPIC );
        NewsletterBlogHome.createDocumentTopic( blogTopic, null );

        try
        {
            NewsletterBlogTopicService service = new NewsletterBlogTopicService( );
            Field field = NewsletterBlogTopicService.class.getDeclaredField( "_newsletterBlogService" );
            field.setAccessible( true );
            field.set( service, new NewsletterBlogService( )
            {
                @Override
                public String generateDocumentsList( NewsletterBlog newsletterDocument, int nTemplateId, Timestamp datePublishing, String strBaseUrl,
                        AdminUser user, Locale locale )
                {
                    return strBaseUrl;
                }
            } );

            NewsletterTopic topic = new NewsletterTopic( );
            topic.setId( ID_TOPIC );
            topic.setIdNewsletter( newsletter.getId( ) );
            LocalVariables.setLocal( null, newRequest( strHost ), new MockHttpServletResponse( ) );

            return service.getHtmlContent( topic, new AdminUser( ), Locale.ENGLISH );
        }
        finally
        {
            NewsletterBlogHome.deleteDocumentTopic( ID_TOPIC, null );
            NewsLetterHome.remove( newsletter.getId( ), plugin );
        }
    }
}
