package com.noctil.xmltojson.xml;

import com.noctil.xmltojson.model.XmlNode;
import org.springframework.oxm.Unmarshaller;
import org.springframework.oxm.UnmarshallingFailureException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.stream.XMLEventReader;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.stream.events.Attribute;
import javax.xml.stream.events.StartElement;
import javax.xml.stream.events.XMLEvent;
import javax.xml.transform.Source;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.sax.SAXSource;
import javax.xml.transform.stax.StAXSource;
import javax.xml.transform.stream.StreamSource;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Converts one StAX fragment (a single {@code <RECORDING>} element) into an
 * {@link XmlNode} without materialising the whole input document.
 *
 * <p>Spring Batch's {@code StaxEventItemReader} passes a {@link StAXSource} that wraps
 * the fragment event reader. The SAX/stream/DOM branches are defensive fallbacks so the
 * unmarshaller also behaves correctly if it is reused in a different Spring Batch
 * reader configuration.</p>
 */
public class XmlNodeUnmarshaller implements Unmarshaller {

    private final DocumentBuilderFactory documentBuilderFactory;

    public XmlNodeUnmarshaller() {
        this.documentBuilderFactory = createSecureDocumentBuilderFactory();
    }

    @Override
    public Object unmarshal(Source source) throws UnmarshallingFailureException {
        try {
            if (source instanceof StAXSource staxSource) {
                XMLEventReader eventReader = staxSource.getXMLEventReader();
                if (eventReader != null) {
                    return read(eventReader);
                }
                XMLStreamReader streamReader = staxSource.getXMLStreamReader();
                if (streamReader != null) {
                    return read(streamReader);
                }
            }
            if (source instanceof DOMSource domSource) {
                return fromDom(domSource.getNode());
            }
            if (source instanceof SAXSource saxSource) {
                return parse(saxSource.getInputSource());
            }
            if (source instanceof StreamSource streamSource) {
                return parse(toInputSource(streamSource));
            }
            throw new UnmarshallingFailureException("Unsupported XML source type: " + source.getClass().getName());
        } catch (XMLStreamException | ParserConfigurationException | IOException | org.xml.sax.SAXException e) {
            throw new UnmarshallingFailureException("Could not unmarshal XML fragment", e);
        }
    }

    @Override
    public boolean supports(Class<?> clazz) {
        return XmlNode.class.isAssignableFrom(clazz);
    }

    private XmlNode read(XMLEventReader reader) throws XMLStreamException {
        XMLEvent event = reader.nextEvent();
        while (!event.isStartElement()) {
            if (!reader.hasNext()) {
                throw new XMLStreamException("No start element found in XML fragment");
            }
            event = reader.nextEvent();
        }
        return readElement(reader, event.asStartElement());
    }

    private XmlNode readElement(XMLEventReader reader, StartElement startElement) throws XMLStreamException {
        Map<String, String> attributes = new LinkedHashMap<>();
        Iterator<?> attributeIterator = startElement.getAttributes();
        while (attributeIterator.hasNext()) {
            Attribute attribute = (Attribute) attributeIterator.next();
            attributes.put(localName(attribute.getName().getLocalPart()), attribute.getValue());
        }

        List<XmlNode> children = new ArrayList<>();
        StringBuilder text = new StringBuilder();

        while (reader.hasNext()) {
            XMLEvent event = reader.nextEvent();
            if (event.isStartElement()) {
                children.add(readElement(reader, event.asStartElement()));
            } else if (event.isCharacters()) {
                text.append(event.asCharacters().getData());
            } else if (event.isEndElement()) {
                break;
            }
        }

        return new XmlNode(localName(startElement.getName().getLocalPart()), attributes, text.toString(), children);
    }

    private XmlNode read(XMLStreamReader reader) throws XMLStreamException {
        while (reader.getEventType() != XMLStreamConstants.START_ELEMENT) {
            if (!reader.hasNext()) {
                throw new XMLStreamException("No start element found in XML fragment");
            }
            reader.next();
        }
        return readElement(reader);
    }

    private XmlNode readElement(XMLStreamReader reader) throws XMLStreamException {
        String name = localName(reader.getLocalName());
        Map<String, String> attributes = new LinkedHashMap<>();
        for (int i = 0; i < reader.getAttributeCount(); i++) {
            attributes.put(localName(reader.getAttributeLocalName(i)), reader.getAttributeValue(i));
        }

        List<XmlNode> children = new ArrayList<>();
        StringBuilder text = new StringBuilder();

        while (reader.hasNext()) {
            int event = reader.next();
            if (event == XMLStreamConstants.START_ELEMENT) {
                children.add(readElement(reader));
            } else if (event == XMLStreamConstants.CHARACTERS
                    || event == XMLStreamConstants.CDATA
                    || event == XMLStreamConstants.SPACE) {
                text.append(reader.getText());
            } else if (event == XMLStreamConstants.END_ELEMENT) {
                break;
            }
        }

        return new XmlNode(name, attributes, text.toString(), children);
    }

    private XmlNode parse(org.xml.sax.InputSource inputSource)
            throws ParserConfigurationException, IOException, org.xml.sax.SAXException {
        Document document = documentBuilderFactory.newDocumentBuilder().parse(inputSource);
        return fromDom(document.getDocumentElement());
    }

    private XmlNode fromDom(Node node) {
        if (node instanceof Document document) {
            node = document.getDocumentElement();
        }
        if (!(node instanceof Element element)) {
            throw new UnmarshallingFailureException("Expected an XML element but found: " + node.getNodeName());
        }

        Map<String, String> attributes = new LinkedHashMap<>();
        NamedNodeMap attributeNodes = element.getAttributes();
        for (int i = 0; i < attributeNodes.getLength(); i++) {
            Node attribute = attributeNodes.item(i);
            attributes.put(localName(attribute.getNodeName()), attribute.getNodeValue());
        }

        List<XmlNode> children = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        NodeList childNodes = element.getChildNodes();
        for (int i = 0; i < childNodes.getLength(); i++) {
            Node child = childNodes.item(i);
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                children.add(fromDom(child));
            } else if (child.getNodeType() == Node.TEXT_NODE || child.getNodeType() == Node.CDATA_SECTION_NODE) {
                text.append(child.getNodeValue());
            }
        }

        return new XmlNode(localName(element.getTagName()), attributes, text.toString(), children);
    }

    private static org.xml.sax.InputSource toInputSource(StreamSource streamSource) {
        org.xml.sax.InputSource inputSource = new org.xml.sax.InputSource();
        inputSource.setPublicId(streamSource.getPublicId());
        inputSource.setSystemId(streamSource.getSystemId());
        if (streamSource.getReader() != null) {
            inputSource.setCharacterStream(streamSource.getReader());
        } else {
            inputSource.setByteStream(streamSource.getInputStream());
        }
        return inputSource;
    }

    private static String localName(String name) {
        int colon = name.indexOf(':');
        return colon >= 0 ? name.substring(colon + 1) : name;
    }

    private static DocumentBuilderFactory createSecureDocumentBuilderFactory() {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        setFeature(factory, XMLConstants.FEATURE_SECURE_PROCESSING, true);
        setFeature(factory, "http://apache.org/xml/features/disallow-doctype-decl", true);
        setFeature(factory, "http://xml.org/sax/features/external-general-entities", false);
        setFeature(factory, "http://xml.org/sax/features/external-parameter-entities", false);
        setFeature(factory, "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        try {
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        } catch (IllegalArgumentException ignored) {
            // Not every JAXP implementation supports these attributes.
        }
        return factory;
    }

    private static void setFeature(DocumentBuilderFactory factory, String feature, boolean value) {
        try {
            factory.setFeature(feature, value);
        } catch (ParserConfigurationException ignored) {
            // Keep the defaults of JAXP implementations that do not know the feature.
        }
    }
}
