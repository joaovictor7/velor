package app.velor.core.common.error

/**
 * Marks an app exception whose message is fixed text, never built from a response body, user input or stored
 * values. Only these messages are kept in error reports and logs.
 */
interface ReportableMessage
